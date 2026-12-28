package com.mitocode.controller;

import com.mitocode.config.MapperConfig;
import com.mitocode.config.MessageConfig;
import com.mitocode.model.Medic;
import com.mitocode.model.Specialty;
import com.mitocode.repository.IMedicRepo;
import com.mitocode.repository.ISpecialtyRepo;
import com.mitocode.service.impl.MedicServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

//Slice web sin base de datos: controller, service, CRUDImpl, medicMapper y handler reales; solo los repositorios son mock
@WebMvcTest(MedicContoller.class)
@Import({MedicServiceImpl.class, MapperConfig.class, MessageConfig.class})
class MedicControllerTest {

    private static final String URL = "/v1/medics";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IMedicRepo repo;

    @MockitoBean
    private ISpecialtyRepo specialtyRepo;

    private static final Specialty CARDIOLOGY = new Specialty(2, "Cardiology", "Heart");
    private static final Specialty DERMATOLOGY = new Specialty(4, "Dermatology", "Skin");

    private static Medic medic(Integer id) {
        return new Medic(id, CARDIOLOGY, "Juan", "Perez", "CMP-12345", "http://mail.com/juan.png");
    }

    private static Map<String, Object> validFields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("idSpecialty", 2);
        fields.put("primaryName", "Juan");
        fields.put("surname", "Perez");
        fields.put("cmpMedic", "CMP-12345");
        fields.put("photo", "http://mail.com/juan.png");
        return fields;
    }

    private static String json(Map<String, Object> fields) {
        return fields.entrySet().stream()
                .map(field -> "\"" + field.getKey() + "\":" + (field.getValue() instanceof String ? "\"" + field.getValue() + "\"" : field.getValue()))
                .collect(Collectors.joining(",", "{", "}"));
    }

    //Cuerpo valido con un campo reemplazado; value null quita el campo del JSON
    private static String bodyWith(String field, Object value) {
        Map<String, Object> fields = validFields();
        if (value == null) {
            fields.remove(field);
        } else {
            fields.put(field, value);
        }
        return json(fields);
    }

    //POST y PUT reciben multipart/form-data: el DTO viaja en la parte "medic" (la subida del archivo se prueba en MedicPhotoUploadTest)
    private static MockMultipartFile medicPart(String json) {
        return new MockMultipartFile("medic", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartHttpServletRequestBuilder multipartPost(String json) {
        return multipart(URL).file(medicPart(json));
    }

    private static MockMultipartHttpServletRequestBuilder multipartPut(String path, String json) {
        return multipart(HttpMethod.PUT, path).file(medicPart(json));
    }

    @BeforeEach
    void specialtiesExist() {
        when(specialtyRepo.findById(2)).thenReturn(Optional.of(CARDIOLOGY));
        when(specialtyRepo.findById(4)).thenReturn(Optional.of(DERMATOLOGY));
        when(specialtyRepo.findById(77)).thenReturn(Optional.empty());
    }

    @Test
    void findAllReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findAll()).thenReturn(List.of(medic(1)));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].idMedic").value(1))
                .andExpect(jsonPath("$[0].idSpecialty").value(2))
                .andExpect(jsonPath("$[0].primaryName").value("Juan"))
                .andExpect(jsonPath("$[0].surname").value("Perez"))
                .andExpect(jsonPath("$[0].cmpMedic").value("CMP-12345"))
                .andExpect(jsonPath("$[0].photo").value("http://mail.com/juan.png"));
    }

    @Test
    void findByIdReturnsDtoFieldsPopulated() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(medic(1)));

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMedic").value(1))
                .andExpect(jsonPath("$.idSpecialty").value(2))
                .andExpect(jsonPath("$.primaryName").value("Juan"))
                .andExpect(jsonPath("$.surname").value("Perez"))
                .andExpect(jsonPath("$.cmpMedic").value("CMP-12345"))
                .andExpect(jsonPath("$.photo").value("http://mail.com/juan.png"));
    }

    //El frontend depende de esto: @JsonInclude(NON_NULL) omite la clave, no envia null
    @Test
    void findByIdOmitsPhotoWhenNull() throws Exception {
        when(repo.findById(2)).thenReturn(Optional.of(new Medic(2, CARDIOLOGY, "Ana", "Diaz", "CMP-777", null)));

        mockMvc.perform(get(URL + "/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryName").value("Ana"))
                .andExpect(jsonPath("$.photo").doesNotExist());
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
        when(repo.save(any(Medic.class))).thenReturn(medic(7));

        mockMvc.perform(multipartPost(bodyWith("idMedic", 3)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/7")))
                .andExpect(content().string(""));

        ArgumentCaptor<Medic> captor = ArgumentCaptor.forClass(Medic.class);
        verify(repo).save(captor.capture());
        Medic saved = captor.getValue();
        //El id enviado por el cliente se ignora para forzar un INSERT
        assertThat(saved.getIdMedic()).isNull();
        //Se persiste la especialidad leida del repositorio, no la construida por el mapper
        assertThat(saved.getSpecialty()).isSameAs(CARDIOLOGY);
        assertThat(saved.getFirstName()).isEqualTo("Juan");
        assertThat(saved.getLastName()).isEqualTo("Perez");
        assertThat(saved.getCmp()).isEqualTo("CMP-12345");
        assertThat(saved.getPhotoUrl()).isEqualTo("http://mail.com/juan.png");
    }

    @Test
    void saveAcceptsMissingPhoto() throws Exception {
        when(repo.save(any(Medic.class))).thenReturn(new Medic(8, CARDIOLOGY, "Juan", "Perez", "CMP-12345", null));

        mockMvc.perform(multipartPost(bodyWith("photo", null)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/8")));

        ArgumentCaptor<Medic> captor = ArgumentCaptor.forClass(Medic.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getPhotoUrl()).isNull();
    }

    @Test
    void saveAcceptsNullPhoto() throws Exception {
        when(repo.save(any(Medic.class))).thenReturn(new Medic(9, CARDIOLOGY, "Juan", "Perez", "CMP-12345", null));

        //Es lo que envia el formulario del frontend cuando photo queda vacio
        mockMvc.perform(multipartPost("""
                                {"idMedic":null,"idSpecialty":2,"primaryName":"Juan","surname":"Perez","cmpMedic":"CMP-12345","photo":null}
                                """))
                .andExpect(status().isCreated());

        ArgumentCaptor<Medic> captor = ArgumentCaptor.forClass(Medic.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getPhotoUrl()).isNull();
    }

    static Stream<Arguments> invalidValues() {
        return Stream.of(
                Arguments.of("idSpecialty", null),
                Arguments.of("primaryName", null),
                Arguments.of("primaryName", ""),
                Arguments.of("primaryName", "ab"),
                Arguments.of("primaryName", "a".repeat(71)),
                Arguments.of("surname", null),
                Arguments.of("surname", ""),
                Arguments.of("surname", "ab"),
                Arguments.of("surname", "a".repeat(71)),
                Arguments.of("cmpMedic", null),
                Arguments.of("cmpMedic", ""),
                Arguments.of("cmpMedic", "ab"),
                Arguments.of("cmpMedic", "a".repeat(13)),
                Arguments.of("photo", "a".repeat(251))
        );
    }

    @ParameterizedTest
    @MethodSource("invalidValues")
    void saveRejectsValuesThatBreakADataModelRule(String field, Object value) throws Exception {
        mockMvc.perform(multipartPost(bodyWith(field, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(field)));

        //La validacion corta antes del service: no se consulta la especialidad ni se escribe
        verify(specialtyRepo, never()).findById(anyInt());
        verify(repo, never()).save(any(Medic.class));
    }

    @ParameterizedTest
    @MethodSource("invalidValues")
    void updateRejectsValuesThatBreakADataModelRule(String field, Object value) throws Exception {
        mockMvc.perform(multipartPut(URL + "/1", bodyWith(field, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString(field)));

        verify(specialtyRepo, never()).findById(anyInt());
        verify(repo, never()).save(any(Medic.class));
    }

    @Test
    void saveRejectsExplicitNullSpecialty() throws Exception {
        mockMvc.perform(multipartPost("""
                                {"idSpecialty":null,"primaryName":"Juan","surname":"Perez","cmpMedic":"CMP-12345"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("idSpecialty")));

        verify(repo, never()).save(any(Medic.class));
    }

    @Test
    void saveRejectsNonNumericSpecialty() throws Exception {
        mockMvc.perform(multipartPost(bodyWith("idSpecialty", "abc")))
                .andExpect(status().isBadRequest());

        verify(repo, never()).save(any(Medic.class));
    }

    static Stream<Arguments> boundaryValues() {
        return Stream.of(
                Arguments.of("primaryName", "abc"),
                Arguments.of("primaryName", "a".repeat(70)),
                Arguments.of("surname", "abc"),
                Arguments.of("surname", "a".repeat(70)),
                Arguments.of("cmpMedic", "abc"),
                Arguments.of("cmpMedic", "a".repeat(12)),
                Arguments.of("photo", ""),
                Arguments.of("photo", "a".repeat(250))
        );
    }

    @ParameterizedTest
    @MethodSource("boundaryValues")
    void saveAcceptsValuesOnTheBoundaries(String field, Object value) throws Exception {
        when(repo.save(any(Medic.class))).thenReturn(medic(10));

        mockMvc.perform(multipartPost(bodyWith(field, value)))
                .andExpect(status().isCreated());
    }

    @Test
    void saveWithNonExistentSpecialtyReturnsNotFoundAndWritesNothing() throws Exception {
        mockMvc.perform(multipartPost(bodyWith("idSpecialty", 77)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("SPECIALTY ID NOT FOUND: 77"))
                .andExpect(jsonPath("$.details").value(containsString(URL)))
                .andExpect(jsonPath("$.dateTime").exists());

        verify(repo, never()).save(any(Medic.class));
    }

    @Test
    void updateWithNonExistentSpecialtyReturnsNotFoundAndWritesNothing() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(medic(1)));

        mockMvc.perform(multipartPut(URL + "/1", bodyWith("idSpecialty", 77)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("SPECIALTY ID NOT FOUND: 77"));

        verify(repo, never()).save(any(Medic.class));
    }

    //Puntos abiertos del spec: fija la conducta actual, no una decision. Si se decide usar @NotBlank,
    //este test debe cambiar junto con esa decision
    static Stream<Arguments> blankValues() {
        return Stream.of(
                Arguments.of("primaryName", "   "),
                Arguments.of("surname", "   "),
                Arguments.of("cmpMedic", "   ")
        );
    }

    @ParameterizedTest
    @MethodSource("blankValues")
    void saveKeepsAcceptingBlankValuesWhileOpenPointIsUndecided(String field, Object value) throws Exception {
        when(repo.save(any(Medic.class))).thenReturn(medic(11));

        mockMvc.perform(multipartPost(bodyWith(field, value)))
                .andExpect(status().isCreated());
    }

    //Punto abierto: el service no comprueba cmp repetido. Con mock no se prueba la tabla: el entity tampoco declara unique
    @Test
    void saveKeepsAcceptingDuplicateCmpWhileOpenPointIsUndecided() throws Exception {
        when(repo.save(any(Medic.class))).thenReturn(medic(12));

        mockMvc.perform(multipartPost(bodyWith("cmpMedic", "CMP-777")))
                .andExpect(status().isCreated());
        mockMvc.perform(multipartPost(bodyWith("cmpMedic", "CMP-777")))
                .andExpect(status().isCreated());

        verify(repo, times(2)).save(any(Medic.class));
    }

    @Test
    void updateUsesPathIdPersistsAllFieldsAndReturnsDto() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(medic(1)));
        when(repo.save(any(Medic.class))).thenAnswer(call -> call.getArgument(0));

        mockMvc.perform(multipartPut(URL + "/1", """
                                {"idMedic":55,"idSpecialty":4,"primaryName":"Maria","surname":"Lopez","cmpMedic":"CMP-999","photo":"http://mail.com/maria.png"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMedic").value(1))
                .andExpect(jsonPath("$.idSpecialty").value(4))
                .andExpect(jsonPath("$.primaryName").value("Maria"))
                .andExpect(jsonPath("$.surname").value("Lopez"))
                .andExpect(jsonPath("$.cmpMedic").value("CMP-999"))
                .andExpect(jsonPath("$.photo").value("http://mail.com/maria.png"));

        ArgumentCaptor<Medic> captor = ArgumentCaptor.forClass(Medic.class);
        verify(repo).save(captor.capture());
        //CRUDImpl.update asigna el id de la ruta por reflexion con setIdMedic
        assertThat(captor.getValue().getIdMedic()).isEqualTo(1);
        assertThat(captor.getValue().getSpecialty()).isSameAs(DERMATOLOGY);
        assertThat(captor.getValue().getFirstName()).isEqualTo("Maria");
        assertThat(captor.getValue().getLastName()).isEqualTo("Lopez");
        assertThat(captor.getValue().getCmp()).isEqualTo("CMP-999");
        assertThat(captor.getValue().getPhotoUrl()).isEqualTo("http://mail.com/maria.png");
    }

    @Test
    void updateMissingReturnsStandardNotFound() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(multipartPut(URL + "/99", json(validFields())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("ID NOT FOUND: 99"));

        verify(repo, never()).save(any(Medic.class));
    }

    //MedicServiceImpl.update valida la especialidad antes que el id: el status es 404 en ambos casos
    @Test
    void updateMissingWithNonExistentSpecialtyReportsTheSpecialtyFirst() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        mockMvc.perform(multipartPut(URL + "/99", bodyWith("idSpecialty", 77)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("SPECIALTY ID NOT FOUND: 77"));

        verify(repo, never()).save(any(Medic.class));
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(medic(1)));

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

    //Con mock solo se prueba el camino excepcion -> 409, no la FK real de fk_consult_medic
    @Test
    void deleteWithConsultsReturnsConflictWithoutExposingSql() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(medic(1)));
        doThrow(new DataIntegrityViolationException("violates foreign key constraint fk_consult_medic"))
                .when(repo).deleteById(1);

        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("DATA INTEGRITY VIOLATION"))
                .andExpect(jsonPath("$.details").value(containsString(URL + "/1")))
                .andExpect(jsonPath("$.dateTime").exists());
    }
}
