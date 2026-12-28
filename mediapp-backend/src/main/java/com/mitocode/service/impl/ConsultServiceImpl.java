package com.mitocode.service.impl;

import com.mitocode.dto.ConsultProcDTO;
import com.mitocode.dto.IConsultProcDTO;
import com.mitocode.exception.InvalidDateRangeException;
import com.mitocode.model.Consult;
import com.mitocode.model.Exam;
import com.mitocode.repository.IConsultExamRepo;
import com.mitocode.repository.IConsultRepo;
import com.mitocode.repository.IGenericRepo;
import com.mitocode.service.IConsultService;
import lombok.RequiredArgsConstructor;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ConsultServiceImpl extends CRUDImpl<Consult, Integer> implements IConsultService {

    private final IConsultRepo repo;
    private final IConsultExamRepo consultExamRepo;

    @Override
    protected IGenericRepo<Consult, Integer> getRepo() {
        return repo;
    }

    //rollbackFor: por defecto Spring solo hace rollback con excepciones unchecked
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Consult saveTransactional(Consult consult, List<Exam> exams) throws Exception {
        //Se ignoran los ids enviados por el cliente para forzar INSERT (igual que CRUDImpl.save)
        consult.setIdConsult(null);
        consult.getDetails().forEach(d -> d.setIdDetail(null));

        //details es mappedBy = "consult": sin la referencia inversa id_consult quedaria null
        consult.getDetails().forEach(d -> d.setConsult(consult));

        //INSERT consult + consult_detail (cascade); con IDENTITY el id ya esta disponible
        repo.save(consult);

        //INSERT consult_exam; cualquier fallo revierte las tres tablas
        exams.forEach(e -> consultExamRepo.saveExam(consult.getIdConsult(), e.getIdExam()));

        return consult;
    }

    @Override
    public List<Consult> search(LocalDate from, LocalDate to, String dni, String fullName) throws Exception {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException("FROM DATE IS AFTER TO DATE");
        }

        //consultDate es LocalDateTime: el limite superior es el inicio del dia siguiente para incluir todo el dia "to"
        LocalDateTime fromDate = from == null ? null : from.atStartOfDay();
        LocalDateTime toDate = to == null ? null : to.plusDays(1).atStartOfDay();

        return repo.search(fromDate, toDate, normalize(dni), normalize(fullName));
    }

    @Override
    public List<Exam> findExamsByConsult(Integer idConsult) throws Exception {
        //Sin esto una consulta inexistente responderia 200 con lista vacia en vez de 404
        var _ = this.findById(idConsult);

        return consultExamRepo.findExamsByConsult(idConsult);
    }

    //Sin texto devuelve "" y no null (ver IConsultRepo.search); los espacios repetidos no deben impedir la coincidencia
    private String normalize(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }

    @Override
    public Consult update(Integer id, Consult consult) throws Exception {
        consult.getDetails().forEach(d -> d.setConsult(consult));
        return super.update(id, consult);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(Integer id) throws Exception {
        //Primero consult_exam, si no la FK fk_consult_exam_consult impide borrar la consulta
        consultExamRepo.deleteByConsult(id);
        super.delete(id);
    }

    @Override
    public List<ConsultProcDTO> callProcedureOrFunctionManual() {
        return repo.callProcedureOrFunctionManual();
    }

    @Override
    public List<ConsultProcDTO> callProcedureOrFunctionNative() {
        return repo.callProcedureOrFunctionNative();
    }

    @Override
    public List<IConsultProcDTO> callProcedureOrFunctionProjection() {
        return repo.callProcedureOrFunctionProjection();
    }

    @Override
    public byte[] generateReport() throws Exception {
        Map<String, Object> params = new HashMap<>();
        params.put("txt_title","Reporte de Consultas");

        File file = new ClassPathResource("/reports/consultas.jasper").getFile();
        JasperPrint print = JasperFillManager.fillReport(file.getPath(), params, new JRBeanCollectionDataSource(callProcedureOrFunctionNative()));
        return JasperExportManager.exportReportToPdf(print);
    }

    @Override
    public List<Consult> findByIdConsult(Integer consultId) {
        return repo.findByIdConsult(consultId);
    }

    @Override
    public List<Consult> findByConsultDateBetween(LocalDateTime date1, LocalDateTime date2) {
        return repo.findByConsultDateBetween(date1, date2);
    }
}
