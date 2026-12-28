package com.mitocode.model;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

// Clave compuesta de ConsultExam (id_consult + id_exam)
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ConsultExamPK implements Serializable {

    private Integer consult;
    private Integer exam;

}
