package com.mitocode.repository;

import com.mitocode.dto.ConsultProcDTO;
import com.mitocode.dto.IConsultProcDTO;
import com.mitocode.model.Consult;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface IConsultRepo extends IGenericRepo<Consult, Integer> {

    //Una fecha null no restringe. El CAST da tipo al parametro: sin el, PostgreSQL no puede deducirlo en "? IS NULL"
    //dni y fullName nunca son null: LOCATE no da tipo a un null y PostgreSQL lo recibiria como bytea (lower(bytea) no existe).
    //Sin filtro llegan como "": LOCATE('', texto) es 1, asi no restringen. Las tres columnas son NOT NULL
    //LOCATE y no LIKE: un % o _ escrito por el usuario es texto normal, no un comodin
    //JOIN FETCH: evita una consulta extra por fila al mapear paciente, medico y detalles al DTO
    @Query("""
            SELECT c FROM Consult c
            JOIN FETCH c.patient p
            JOIN FETCH c.medic
            LEFT JOIN FETCH c.details
            WHERE (CAST(:fromDate AS LocalDateTime) IS NULL OR c.consultDate >= :fromDate)
            AND (CAST(:toDate AS LocalDateTime) IS NULL OR c.consultDate < :toDate)
            AND LOCATE(:dni, p.dni) > 0
            AND LOCATE(LOWER(:fullName), LOWER(CONCAT(p.firstName, ' ', p.lastName))) > 0
            ORDER BY c.consultDate DESC, c.idConsult DESC
            """)
    List<Consult> search(@Param("fromDate") LocalDateTime fromDate,
                         @Param("toDate") LocalDateTime toDate,
                         @Param("dni") String dni,
                         @Param("fullName") String fullName);

    @Query(value = "select * from fn_list()", nativeQuery = true)
    List<ConsultProcDTO> callProcedureOrFunctionManual();

    @Query(value = "select * from fn_list()", nativeQuery = true)
    List<ConsultProcDTO> callProcedureOrFunctionNative();

    @Query(value = "select * from fn_list()", nativeQuery = true)
    List<IConsultProcDTO> callProcedureOrFunctionProjection();

    List<Consult> findByIdConsult(Integer consultId);
    List<Consult> findByConsultDateBetween(LocalDateTime consultDate, LocalDateTime consultDate2);
}
