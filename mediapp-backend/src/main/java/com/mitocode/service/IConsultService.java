package com.mitocode.service;

import com.mitocode.dto.ConsultProcDTO;
import com.mitocode.dto.IConsultProcDTO;
import com.mitocode.model.Consult;
import com.mitocode.model.Exam;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface IConsultService extends ICRUD<Consult, Integer> {

    Consult saveTransactional(Consult consult, List<Exam> exams) throws Exception;

    //Todos los filtros son opcionales: los que llegan en null o en blanco no restringen el resultado
    List<Consult> search(LocalDate from, LocalDate to, String dni, String fullName) throws Exception;

    List<Exam> findExamsByConsult(Integer idConsult) throws Exception;

    List<ConsultProcDTO> callProcedureOrFunctionManual();
    List<ConsultProcDTO> callProcedureOrFunctionNative();
    List<IConsultProcDTO> callProcedureOrFunctionProjection();
    byte[] generateReport() throws Exception;
    List<Consult> findByIdConsult(Integer consultId);
    List<Consult> findByConsultDateBetween(LocalDateTime date1, LocalDateTime date2);
}
