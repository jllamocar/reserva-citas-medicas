package com.mitocode.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.persistence.Column;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExamDTO {

    private Integer idExam;

    @NotNull
    //@NotEmpty
    //@NotEmpty
    @Size(min = 3, max = 50, message = "{name.size}")
    private String nameExam;

    @NotNull
    @Size(min = 15, max = 150, message = "{description.size}")
    private String descriptionExam;

    /*@Max(100) //Es para numeros private int age
    @Min(1) //Es para numeros private int age2
    @Past //Es para fechas
    @Future //Es para fechas pasadas y fechas futuras
    @Positive //Es para valores positivos toma numericos
    @Negative //Es para valores negativos toma numericos
    @Email //Es para cadenas de texto private String Email
    @Pattern(regexp = "^[a-zA-Z0-9]") //Es para expresion de texto private String email2*/

}
