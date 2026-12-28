package com.mitocode.controller;

import com.mitocode.config.MapperConfig;
import com.mitocode.config.MessageConfig;
import com.mitocode.model.Consult;
import com.mitocode.model.ConsultDetail;
import com.mitocode.model.Exam;
import com.mitocode.model.Medic;
import com.mitocode.model.Patient;
import com.mitocode.model.Specialty;
import com.mitocode.model.User;
import com.mitocode.repository.IConsultExamRepo;
import com.mitocode.repository.IConsultRepo;
import com.mitocode.service.impl.ConsultServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//Slice web sin base de datos: controller, service, mapper y handler reales; solo el repositorio es mock.
//La consulta JPQL no se ejecuta aqui
@WebMvcTest(ConsultController.class)
@Import({ConsultServiceImpl.class, MapperConfig.class, MessageConfig.class})
class ConsultSearchTest {

    private static final String URL = "/v1/consults/search";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IConsultRepo repo;

    @MockitoBean
    private IConsultExamRepo consultExamRepo;

    private static Consult consult() {
        Specialty specialty = new Specialty();
        specialty.setIdSpecialty(3);

        Medic medic = new Medic();
        medic.setIdMedic(2);
        medic.setFirstName("Ana");
        medic.setLastName("Diaz");
        medic.setCmp("CMP-456");
        medic.setSpecialty(specialty);

        User user = new User();
        user.setIdUser(1);

        ConsultDetail detail = new ConsultDetail();
        detail.setIdDetail(9);
        detail.setDiagnosis("Gripe");
        detail.setTreatment("Reposo");

        Consult consult = new Consult();
        consult.setIdConsult(7);
        consult.setPatient(new Patient(1, "Juan", "Perez", "12345678", "Av. Lima 123", "987654321", "juan@mail.com"));
        consult.setMedic(medic);
        consult.setUser(user);
        consult.setNumConsult("C1");
        consult.setConsultDate(LocalDateTime.of(2026, 11, 4, 16, 30));
        consult.setDetails(List.of(detail));
        return consult;
    }

    @Test
    void withoutFiltersSearchesWithoutRestrictions() throws Exception {
        when(repo.search(null, null, "", "")).thenReturn(List.of(consult()));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void mapsTheConsultToTheDtoTheTableReads() throws Exception {
        when(repo.search(null, null, "", "")).thenReturn(List.of(consult()));

        mockMvc.perform(get(URL))
                .andExpect(jsonPath("$[0].idConsult").value(7))
                .andExpect(jsonPath("$[0].consultDate").value("2026-11-04T16:30:00"))
                .andExpect(jsonPath("$[0].patient.firstName").value("Juan"))
                .andExpect(jsonPath("$[0].patient.lastName").value("Perez"))
                .andExpect(jsonPath("$[0].medic.primaryName").value("Ana"))
                .andExpect(jsonPath("$[0].medic.surname").value("Diaz"))
                .andExpect(jsonPath("$[0].medic.idSpecialty").value(3))
                .andExpect(jsonPath("$[0].details[0].diagnosis").value("Gripe"));
    }

    @Test
    void noMatchesIsAnEmptyListNotAnError() throws Exception {
        when(repo.search(null, null, "99999999", "")).thenReturn(List.of());

        mockMvc.perform(get(URL).param("dni", "99999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theRangeCoversTheWholeToDay() throws Exception {
        LocalDateTime startOfFrom = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime startOfDayAfterTo = LocalDateTime.of(2026, 11, 5, 0, 0);
        when(repo.search(startOfFrom, startOfDayAfterTo, "", "")).thenReturn(List.of(consult()));

        mockMvc.perform(get(URL).param("from", "2026-11-01").param("to", "2026-11-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void fromEqualToToSearchesThatSingleDay() throws Exception {
        LocalDateTime day = LocalDateTime.of(2026, 11, 4, 0, 0);
        when(repo.search(day, day.plusDays(1), "", "")).thenReturn(List.of(consult()));

        mockMvc.perform(get(URL).param("from", "2026-11-04").param("to", "2026-11-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void anOpenRangeOnlySendsTheBoundItHas() throws Exception {
        mockMvc.perform(get(URL).param("from", "2026-11-01")).andExpect(status().isOk());
        verify(repo).search(LocalDateTime.of(2026, 11, 1, 0, 0), null, "", "");

        mockMvc.perform(get(URL).param("to", "2026-11-04")).andExpect(status().isOk());
        verify(repo).search(null, LocalDateTime.of(2026, 11, 5, 0, 0), "", "");
    }

    @Test
    void dniAndFullNameAreForwardedTogether() throws Exception {
        mockMvc.perform(get(URL).param("dni", "1234").param("fullName", "juan perez")).andExpect(status().isOk());

        verify(repo).search(null, null, "1234", "juan perez");
    }

    @Test
    //Nunca null: un null en LOCATE llegaria a PostgreSQL como bytea (ver IConsultRepo.search)
    void blankTextFiltersAreSentAsEmptyNotNull() throws Exception {
        mockMvc.perform(get(URL).param("dni", "   ").param("fullName", "")).andExpect(status().isOk());

        verify(repo).search(null, null, "", "");
    }

    @Test
    void textFiltersAreTrimmedAndTheirSpacesCollapsed() throws Exception {
        mockMvc.perform(get(URL).param("fullName", "  juan   perez ")).andExpect(status().isOk());

        verify(repo).search(null, null, "", "juan perez");
    }

    @Test
    void fromAfterToIsABadRequestWithTheProjectErrorTemplate() throws Exception {
        mockMvc.perform(get(URL).param("from", "2026-11-05").param("to", "2026-11-04"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("FROM DATE IS AFTER TO DATE"))
                .andExpect(jsonPath("$.details").value(containsString(URL)));

        verify(repo, never()).search(any(), any(), any(), any());
    }

    @Test
    void aMalformedDateIsABadRequestNotAServerError() throws Exception {
        mockMvc.perform(get(URL).param("from", "04/11/2026")).andExpect(status().isBadRequest());

        verify(repo, never()).search(any(), any(), any(), any());
    }

    @Test
    void examsOfAConsultUseTheDtoFieldNames() throws Exception {
        when(repo.findById(7)).thenReturn(Optional.of(consult()));
        when(consultExamRepo.findExamsByConsult(7)).thenReturn(List.of(new Exam(4, "Hemograma", "Conteo de celulas sanguineas")));

        mockMvc.perform(get("/v1/consults/7/exams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].idExam").value(4))
                .andExpect(jsonPath("$[0].nameExam").value("Hemograma"))
                .andExpect(jsonPath("$[0].descriptionExam").value("Conteo de celulas sanguineas"));
    }

    @Test
    void aConsultWithoutExamsIsAnEmptyList() throws Exception {
        when(repo.findById(7)).thenReturn(Optional.of(consult()));
        when(consultExamRepo.findExamsByConsult(7)).thenReturn(List.of());

        mockMvc.perform(get("/v1/consults/7/exams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void examsOfAMissingConsultIsNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(get("/v1/consults/99/exams")).andExpect(status().isNotFound());

        verify(consultExamRepo, never()).findExamsByConsult(any());
    }

    @Test
    void findByIdStillRespondsNextToTheSearchRoute() throws Exception {
        when(repo.findById(7)).thenReturn(Optional.of(consult()));

        mockMvc.perform(get("/v1/consults/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idConsult").value(7));
    }

}
