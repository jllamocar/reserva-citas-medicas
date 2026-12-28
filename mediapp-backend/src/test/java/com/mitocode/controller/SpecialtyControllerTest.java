package com.mitocode.controller;

import com.mitocode.config.MapperConfig;
import com.mitocode.config.MessageConfig;
import com.mitocode.model.Specialty;
import com.mitocode.repository.ISpecialtyRepo;
import com.mitocode.service.impl.SpecialtyServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//Slice web sin base de datos: controller, service, CRUDImpl, mapper y handler reales; solo el repositorio es mock
@WebMvcTest(SpecialtyController.class)
@Import({SpecialtyServiceImpl.class, MapperConfig.class, MessageConfig.class})
class SpecialtyControllerTest {

    private static final String URL = "/v1/specialties";
    private static final String VALID_BODY = """
            {"nameSpecialty":"Cardiologia","descriptionSpecialty":"Enfermedades del corazon"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ISpecialtyRepo repo;

    @Test
    void findAllReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findAll()).thenReturn(List.of(new Specialty(1, "Cardiologia", "Enfermedades del corazon")));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].idSpecialty").value(1))
                .andExpect(jsonPath("$[0].nameSpecialty").value("Cardiologia"))
                .andExpect(jsonPath("$[0].descriptionSpecialty").value("Enfermedades del corazon"))
                .andExpect(jsonPath("$[0].name").doesNotExist())
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void findByIdReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(new Specialty(1, "Cardiologia", "Enfermedades del corazon")));

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idSpecialty").value(1))
                .andExpect(jsonPath("$.nameSpecialty").value("Cardiologia"))
                .andExpect(jsonPath("$.descriptionSpecialty").value("Enfermedades del corazon"));
    }

    @Test
    void findByIdMissingReturnsStandardNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(get(URL + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("ID NOT FOUND: 99"))
                .andExpect(jsonPath("$.details").value(containsString(URL + "/99")))
                .andExpect(jsonPath("$.dateTime").exists());
    }

    @Test
    void saveMapsDtoToEntityAndReturnsCreatedWithLocation() throws Exception {
        when(repo.save(any(Specialty.class))).thenReturn(new Specialty(7, "Cardiologia", "Enfermedades del corazon"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idSpecialty":3,"nameSpecialty":"Cardiologia","descriptionSpecialty":"Enfermedades del corazon"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/7")))
                .andExpect(content().string(""));

        ArgumentCaptor<Specialty> captor = ArgumentCaptor.forClass(Specialty.class);
        verify(repo).save(captor.capture());
        //El id enviado por el cliente se ignora para forzar un INSERT
        assertThat(captor.getValue().getIdSpecialty()).isNull();
        assertThat(captor.getValue().getName()).isEqualTo("Cardiologia");
        assertThat(captor.getValue().getDescription()).isEqualTo("Enfermedades del corazon");
    }

    @Test
    void saveAcceptsShortValuesBecauseOnlyRequiredAndMaxApply() throws Exception {
        when(repo.save(any(Specialty.class))).thenReturn(new Specialty(8, "A", "B"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nameSpecialty":"A","descriptionSpecialty":"B"}
                                """))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"nameSpecialty\":\"\",\"descriptionSpecialty\":\"Valida\"}",
            "{\"nameSpecialty\":\"   \",\"descriptionSpecialty\":\"Valida\"}",
            "{\"descriptionSpecialty\":\"Valida\"}",
            "{\"nameSpecialty\":\"Valido\",\"descriptionSpecialty\":\"\"}",
            "{\"nameSpecialty\":\"Valido\",\"descriptionSpecialty\":\"   \"}",
            "{\"nameSpecialty\":\"Valido\"}",
            //Los nombres de la entidad no forman parte del contrato
            "{\"name\":\"Valido\",\"description\":\"Valida\"}"
    })
    void saveRejectsMissingOrBlankFields(String body) throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Specialty")));

        verify(repo, never()).save(any(Specialty.class));
    }

    @Test
    void saveRejectsValuesOverMaxLength() throws Exception {
        String longName = "{\"nameSpecialty\":\"" + "a".repeat(51) + "\",\"descriptionSpecialty\":\"Valida\"}";
        String longDescription = "{\"nameSpecialty\":\"Valido\",\"descriptionSpecialty\":\"" + "a".repeat(151) + "\"}";

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(longName))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(longDescription))
                .andExpect(status().isBadRequest());

        verify(repo, never()).save(any(Specialty.class));
    }

    @Test
    void updateUsesPathIdAndReturnsDto() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(new Specialty(1, "Antes", "Antes")));
        when(repo.save(any(Specialty.class))).thenAnswer(call -> call.getArgument(0));

        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idSpecialty":55,"nameSpecialty":"Neurologia","descriptionSpecialty":"Sistema nervioso"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idSpecialty").value(1))
                .andExpect(jsonPath("$.nameSpecialty").value("Neurologia"))
                .andExpect(jsonPath("$.descriptionSpecialty").value("Sistema nervioso"));
    }

    @Test
    void updateMissingReturnsStandardNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(put(URL + "/99").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("ID NOT FOUND: 99"));

        verify(repo, never()).save(any(Specialty.class));
    }

    @Test
    void updateRejectsEmptyFields() throws Exception {
        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nameSpecialty":"","descriptionSpecialty":""}
                                """))
                .andExpect(status().isBadRequest());

        verify(repo, never()).save(any(Specialty.class));
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(new Specialty(1, "Cardiologia", "Enfermedades del corazon")));

        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(repo).deleteById(1);
    }

    @Test
    void deleteMissingReturnsStandardNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(delete(URL + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("ID NOT FOUND: 99"));

        verify(repo, never()).deleteById(any());
    }
}
