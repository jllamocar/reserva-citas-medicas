package com.mitocode.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

//Body del POST transaccional: la consulta con sus detalles + los examenes solicitados
@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConsultListExamDTO {

    @NotNull
    @Valid
    private ConsultDTO consult;

    //Lista vacia permitida (consulta sin examenes); null -> 400. El wizard envia el Exam completo, por eso @Valid no lo rechaza
    @NotNull
    @Valid
    private List<ExamDTO> lstExam;

}
