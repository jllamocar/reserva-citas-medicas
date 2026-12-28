package com.mitocode.service;

import com.mitocode.dto.MedibotMessageDTO;

import java.util.List;

public interface IMedibotService {

    //Retorna el texto de la respuesta del asistente
    String ask(String message, List<MedibotMessageDTO> history);

}
