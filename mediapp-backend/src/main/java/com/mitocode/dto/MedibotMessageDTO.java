package com.mitocode.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

//Un turno previo de la conversacion: el backend no guarda memoria, el frontend la reenvia
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MedibotMessageDTO {

    @NotNull
    @Pattern(regexp = "user|assistant")
    private String role;

    @NotBlank
    @Size(max = 8000)
    private String content;

}
