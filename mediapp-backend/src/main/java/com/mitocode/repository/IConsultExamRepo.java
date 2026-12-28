package com.mitocode.repository;

import com.mitocode.model.ConsultExam;
import com.mitocode.model.ConsultExamPK;
import com.mitocode.model.Exam;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IConsultExamRepo extends IGenericRepo<ConsultExam, ConsultExamPK> {

    //Consult no tiene relacion hacia ConsultExam, por eso se inserta con SQL nativo
    @Modifying
    @Query(value = "INSERT INTO consult_exam(id_consult, id_exam) VALUES (:idConsult, :idExam)", nativeQuery = true)
    Integer saveExam(@Param("idConsult") Integer idConsult, @Param("idExam") Integer idExam);

    @Modifying
    @Query(value = "DELETE FROM consult_exam WHERE id_consult = :idConsult", nativeQuery = true)
    Integer deleteByConsult(@Param("idConsult") Integer idConsult);

    @Query("SELECT e FROM ConsultExam ce JOIN ce.exam e WHERE ce.consult.idConsult = :idConsult ORDER BY e.name")
    List<Exam> findExamsByConsult(@Param("idConsult") Integer idConsult);

}
