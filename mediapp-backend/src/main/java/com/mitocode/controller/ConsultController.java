package com.mitocode.controller;

import com.mitocode.dto.*;
import com.mitocode.model.Consult;
import com.mitocode.model.Exam;
import com.mitocode.service.IConsultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/v1/consults")
@RequiredArgsConstructor
public class ConsultController {

    private final IConsultService service;
    private final ModelMapper consultMapper;
    private final ModelMapper defaultMapper;

    @GetMapping
    public ResponseEntity<List<ConsultDTO>> findAll() throws Exception {
        List<ConsultDTO> list = service.findAll().stream().map(this::convertToDto).toList();

        return ResponseEntity.ok(list);
    }

    //Solo lectura: /search tiene prioridad sobre /{id} por ser una ruta literal. Sin filtros devuelve todas las consultas
    @GetMapping("/search")
    public ResponseEntity<List<ConsultDTO>> search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String dni,
            @RequestParam(required = false) String fullName) throws Exception {
        List<ConsultDTO> list = service.search(from, to, dni, fullName).stream().map(this::convertToDto).toList();

        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ConsultDTO> findById(@PathVariable Integer id) throws Exception {
        Consult consult = service.findById(id);
        ConsultDTO consultDTO = this.convertToDto(consult);

        return ResponseEntity.ok(consultDTO);
    }

    //defaultMapper y no consultMapper: su estrategia STRICT no enlaza name con nameExam (igual que ExamContoller)
    @GetMapping("/{id}/exams")
    public ResponseEntity<List<ExamDTO>> findExams(@PathVariable Integer id) throws Exception {
        List<ExamDTO> list = service.findExamsByConsult(id).stream().map(e -> defaultMapper.map(e, ExamDTO.class)).toList();

        return ResponseEntity.ok(list);
    }

    //Unico POST: registra consult, consult_detail y consult_exam en una sola transaccion
    @PostMapping
    public ResponseEntity<Void> save(@Valid @RequestBody ConsultListExamDTO dto) throws Exception {
        Consult consult = this.convertToEntity(dto.getConsult());
        List<Exam> exams = dto.getLstExam().stream().map(e -> consultMapper.map(e, Exam.class)).toList();
        Consult obj = service.saveTransactional(consult, exams);

        //localhost:8080/v1/consults/1
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(obj.getIdConsult())
                .toUri();

        return ResponseEntity.created(location).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<ConsultDTO> update(@PathVariable Integer id, @Valid @RequestBody ConsultDTO dto) throws Exception {
        Consult consult = this.convertToEntity(dto);
        Consult obj = service.update(id, consult);
        ConsultDTO consultDTO = this.convertToDto(obj);

        return ResponseEntity.ok(consultDTO);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) throws Exception {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    //Utilitario
    private Consult convertToEntity(ConsultDTO dto){
        return consultMapper.map(dto, Consult.class);
    }

    private ConsultDTO convertToDto(Consult consult){
        return consultMapper.map(consult, ConsultDTO.class);
    }

    @GetMapping("/callProcedureManual")
    public ResponseEntity<List<?>> callProcedureManual(){
        return ResponseEntity.ok(service.callProcedureOrFunctionManual());
    }

    @GetMapping("/callProcedureNative")
    public ResponseEntity<List<ConsultProcDTO>> callProcedureNative(){
        return ResponseEntity.ok(service.callProcedureOrFunctionNative());
    }

    @GetMapping("/callProcedureProjection")
    public ResponseEntity<List<IConsultProcDTO>> callProcedureProjection(){
        return ResponseEntity.ok(service.callProcedureOrFunctionProjection());
    }

    //@GetMapping(value = "/generateReport", produces = MediaType.APPLICATION_PDF_VALUE)
    @GetMapping(value = "/generateReport", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]>generateReport() throws Exception{
        return ResponseEntity.ok(service.generateReport());
    }

}
