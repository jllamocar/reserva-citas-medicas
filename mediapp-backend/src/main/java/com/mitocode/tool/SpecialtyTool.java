package com.mitocode.tool;

import com.mitocode.dto.SpecialtyDTO;
import com.mitocode.model.Specialty;
import com.mitocode.service.ISpecialtyService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.modelmapper.TypeToken;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

//Lo usa MediBot para mostrar el nombre de la especialidad de cada medico (MedicDTO solo trae idSpecialty)
@Component
@RequiredArgsConstructor
public class SpecialtyTool {

    private final ISpecialtyService service;
    private final ModelMapper specialtyMapper;

    @Tool(name = "findAllSpecialties", description = "Buscar todas las especialidades (idSpecialty y nameSpecialty) / Search for all specialties")
    public List<SpecialtyDTO> findAllSpecialties() throws Exception {
        List<Specialty> specialties = service.findAll();
        return specialtyMapper.map(specialties, new TypeToken<List<SpecialtyDTO>>() {}.getType());
    }
}
