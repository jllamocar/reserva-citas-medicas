package com.mitocode.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MedibotRequestDTO {

    @NotBlank
    @Size(max = 2000)
    private String message;

    //Opcional: turnos anteriores, del mas antiguo al mas reciente
    @Valid
    @Size(max = 20)
    private List<MedibotMessageDTO> history;

}
