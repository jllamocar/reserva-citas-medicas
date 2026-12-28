package com.mitocode.controller;

import com.mitocode.dto.MedibotRequestDTO;
import com.mitocode.dto.MedibotResponseDTO;
import com.mitocode.service.IMedibotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/medibot")
@RequiredArgsConstructor
public class MedibotController {

    private final IMedibotService service;

    //No crea recursos: responde 200 con el texto del asistente
    @PostMapping
    public ResponseEntity<MedibotResponseDTO> ask(@Valid @RequestBody MedibotRequestDTO dto) {
        String reply = service.ask(dto.getMessage(), dto.getHistory());
        return ResponseEntity.ok(new MedibotResponseDTO(reply));
    }

}
