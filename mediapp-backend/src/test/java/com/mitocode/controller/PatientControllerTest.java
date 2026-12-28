package com.mitocode.controller;

import com.mitocode.config.MapperConfig;
import com.mitocode.config.MessageConfig;
import com.mitocode.model.Patient;
import com.mitocode.repository.IPatientRepo;
import com.mitocode.service.impl.PatientServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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
@WebMvcTest(PatientController.class)
@Import({PatientServiceImpl.class, MapperConfig.class, MessageConfig.class})
class PatientControllerTest {

    private static final String URL = "/v1/patients";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IPatientRepo repo;

    private static Patient patient(Integer id) {
        return new Patient(id, "Juan", "Perez", "12345678", "Av. Lima 123", "987654321", "juan@mail.com");
    }

    private static Map<String, String> validFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("firstName", "Juan");
        fields.put("lastName", "Perez");
        fields.put("dni", "12345678");
        fields.put("address", "Av. Lima 123");
        fields.put("phone", "987654321");
        fields.put("email", "juan@mail.com");
        return fields;
    }

    private static String json(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(field -> "\"" + field.getKey() + "\":\"" + field.getValue() + "\"")
                .collect(Collectors.joining(",", "{", "}"));
    }

    //Cuerpo valido con un campo reemplazado; value null quita el campo del JSON
    private static String bodyWith(String field, String value) {
        Map<String, String> fields = validFields();
        if (value == null) {
            fields.remove(field);
        } else {
            fields.put(field, value);
        }
        return json(fields);
    }

    @Test
    void findAllReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findAll()).thenReturn(List.of(patient(1)));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].idPatient").value(1))
                .andExpect(jsonPath("$[0].firstName").value("Juan"))
                .andExpect(jsonPath("$[0].lastName").value("Perez"))
                .andExpect(jsonPath("$[0].dni").value("12345678"))
                .andExpect(jsonPath("$[0].address").value("Av. Lima 123"))
                .andExpect(jsonPath("$[0].phone").value("987654321"))
                .andExpect(jsonPath("$[0].email").value("juan@mail.com"));
    }

    @Test
    void findByIdReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(patient(1)));

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idPatient").value(1))
                .andExpect(jsonPath("$.firstName").value("Juan"))
                .andExpect(jsonPath("$.lastName").value("Perez"))
                .andExpect(jsonPath("$.dni").value("12345678"))
                .andExpect(jsonPath("$.address").value("Av. Lima 123"))
                .andExpect(jsonPath("$.phone").value("987654321"))
                .andExpect(jsonPath("$.email").value("juan@mail.com"));
    }

    //El frontend depende de esto: @JsonInclude(NON_NULL) omite las claves, no envia null
    @Test
    void findByIdOmitsOptionalFieldsWhenNull() throws Exception {
        when(repo.findById(2)).thenReturn(Optional.of(new Patient(2, "Ana", "Diaz", "87654321", null, "912345678", null)));

        mockMvc.perform(get(URL + "/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ana"))
                .andExpect(jsonPath("$.address").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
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
    void saveMapsAllFieldsAndReturnsCreatedWithLocation() throws Exception {
        when(repo.save(any(Patient.class))).thenReturn(patient(7));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(bodyWith("idPatient", "3")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/7")))
                .andExpect(content().string(""));

        ArgumentCaptor<Patient> captor = ArgumentCaptor.forClass(Patient.class);
        verify(repo).save(captor.capture());
        Patient saved = captor.getValue();
        //El id enviado por el cliente se ignora para forzar un INSERT
        assertThat(saved.getIdPatient()).isNull();
        assertThat(saved.getFirstName()).isEqualTo("Juan");
        assertThat(saved.getLastName()).isEqualTo("Perez");
        assertThat(saved.getDni()).isEqualTo("12345678");
        assertThat(saved.getAddress()).isEqualTo("Av. Lima 123");
        assertThat(saved.getPhone()).isEqualTo("987654321");
        assertThat(saved.getEmail()).isEqualTo("juan@mail.com");
    }

    @Test
    void saveAcceptsMissingOptionalFields() throws Exception {
        when(repo.save(any(Patient.class))).thenReturn(new Patient(8, "Juan", "Perez", "12345678", null, "987654321", null));

        Map<String, String> fields = validFields();
        fields.remove("address");
        fields.remove("email");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json(fields)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/8")));

        ArgumentCaptor<Patient> captor = ArgumentCaptor.forClass(Patient.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getAddress()).isNull();
        assertThat(captor.getValue().getEmail()).isNull();
    }

    @Test
    void saveAcceptsNullOptionalFields() throws Exception {
        when(repo.save(any(Patient.class))).thenReturn(new Patient(9, "Juan", "Perez", "12345678", null, "987654321", null));

        //Es lo que envia el formulario del frontend cuando estos campos quedan vacios
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idPatient":null,"firstName":"Juan","lastName":"Perez","dni":"12345678","address":null,"phone":"987654321","email":null}
                                """))
                .andExpect(status().isCreated());
    }

    static Stream<Arguments> invalidValues() {
        return Stream.of(
                Arguments.of("firstName", null),
                Arguments.of("firstName", ""),
                Arguments.of("firstName", "ab"),
                Arguments.of("firstName", "a".repeat(71)),
                Arguments.of("lastName", null),
                Arguments.of("lastName", ""),
                Arguments.of("lastName", "ab"),
                Arguments.of("lastName", "a".repeat(71)),
                Arguments.of("dni", null),
                Arguments.of("dni", ""),
                Arguments.of("dni", "1234567"),
                Arguments.of("dni", "123456789"),
                Arguments.of("phone", null),
                Arguments.of("phone", ""),
                Arguments.of("phone", "98765432"),
                Arguments.of("phone", "9876543210"),
                Arguments.of("address", "a".repeat(151)),
                Arguments.of("email", "no-es-un-email"),
                Arguments.of("email", "a".repeat(44) + "@example.com")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidValues")
    void saveRejectsValuesThatBreakADataModelRule(String field, String value) throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(bodyWith(field, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(field)));

        verify(repo, never()).save(any(Patient.class));
    }

    @ParameterizedTest
    @MethodSource("invalidValues")
    void updateRejectsValuesThatBreakADataModelRule(String field, String value) throws Exception {
        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON).content(bodyWith(field, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(field)));

        verify(repo, never()).save(any(Patient.class));
    }

    static Stream<Arguments> boundaryValues() {
        return Stream.of(
                Arguments.of("firstName", "abc"),
                Arguments.of("firstName", "a".repeat(70)),
                Arguments.of("lastName", "abc"),
                Arguments.of("lastName", "a".repeat(70)),
                Arguments.of("address", "a".repeat(150)),
                Arguments.of("email", "a".repeat(43) + "@example.com")
        );
    }

    @ParameterizedTest
    @MethodSource("boundaryValues")
    void saveAcceptsValuesOnTheBoundaries(String field, String value) throws Exception {
        when(repo.save(any(Patient.class))).thenReturn(patient(10));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(bodyWith(field, value)))
                .andExpect(status().isCreated());
    }

    //Puntos abiertos del spec: fija la conducta actual del DTO, no una decision. Si se decide
    //usar @NotBlank o un patron de digitos, este test debe cambiar junto con esa decision
    static Stream<Arguments> openPointValues() {
        return Stream.of(
                Arguments.of("firstName", "   "),
                Arguments.of("lastName", "   "),
                Arguments.of("dni", "abcdefgh"),
                Arguments.of("phone", "abcdefghi")
        );
    }

    @ParameterizedTest
    @MethodSource("openPointValues")
    void saveKeepsAcceptingBlankAndNonDigitValuesWhileOpenPointsAreUndecided(String field, String value) throws Exception {
        when(repo.save(any(Patient.class))).thenReturn(patient(11));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(bodyWith(field, value)))
                .andExpect(status().isCreated());
    }

    @Test
    void updateUsesPathIdPersistsAllFieldsAndReturnsDto() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(patient(1)));
        when(repo.save(any(Patient.class))).thenAnswer(call -> call.getArgument(0));

        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idPatient":55,"firstName":"Maria","lastName":"Lopez","dni":"11112222","address":"Jr. Cusco 45","phone":"933334444","email":"maria@mail.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idPatient").value(1))
                .andExpect(jsonPath("$.firstName").value("Maria"))
                .andExpect(jsonPath("$.lastName").value("Lopez"))
                .andExpect(jsonPath("$.dni").value("11112222"))
                .andExpect(jsonPath("$.address").value("Jr. Cusco 45"))
                .andExpect(jsonPath("$.phone").value("933334444"))
                .andExpect(jsonPath("$.email").value("maria@mail.com"));

        ArgumentCaptor<Patient> captor = ArgumentCaptor.forClass(Patient.class);
        verify(repo).save(captor.capture());
        //CRUDImpl.update asigna el id de la ruta por reflexion con setIdPatient
        assertThat(captor.getValue().getIdPatient()).isEqualTo(1);
        assertThat(captor.getValue().getFirstName()).isEqualTo("Maria");
        assertThat(captor.getValue().getLastName()).isEqualTo("Lopez");
        assertThat(captor.getValue().getDni()).isEqualTo("11112222");
        assertThat(captor.getValue().getAddress()).isEqualTo("Jr. Cusco 45");
        assertThat(captor.getValue().getPhone()).isEqualTo("933334444");
        assertThat(captor.getValue().getEmail()).isEqualTo("maria@mail.com");
    }

    @Test
    void updateMissingReturnsStandardNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(put(URL + "/99").contentType(MediaType.APPLICATION_JSON).content(json(validFields())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("ID NOT FOUND: 99"));

        verify(repo, never()).save(any(Patient.class));
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(patient(1)));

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

    //Con mock solo se prueba el camino excepcion -> 409, no la FK real de fk_consult_patient
    @Test
    void deleteWithConsultsReturnsConflictWithoutExposingSql() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(patient(1)));
        doThrow(new DataIntegrityViolationException("violates foreign key constraint fk_consult_patient"))
                .when(repo).deleteById(1);

        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("DATA INTEGRITY VIOLATION"))
                .andExpect(jsonPath("$.details").value(containsString(URL + "/1")))
                .andExpect(jsonPath("$.dateTime").exists());
    }
}
