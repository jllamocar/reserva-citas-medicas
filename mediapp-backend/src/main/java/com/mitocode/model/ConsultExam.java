package com.mitocode.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Entity
@IdClass(ConsultExamPK.class)
public class ConsultExam {

    @Id
    @ManyToOne
    @EqualsAndHashCode.Include
    @JoinColumn(name = "id_consult", nullable = false, foreignKey = @ForeignKey(name = "fk_consult_exam_consult"))
    private Consult consult;

    @Id
    @ManyToOne
    @EqualsAndHashCode.Include
    @JoinColumn(name = "id_exam", nullable = false, foreignKey = @ForeignKey(name = "fk_consult_exam_exam"))
    private Exam exam;

}
