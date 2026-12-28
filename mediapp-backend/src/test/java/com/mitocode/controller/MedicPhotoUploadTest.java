package com.mitocode.controller;

import com.mitocode.config.MapperConfig;
import com.mitocode.config.MessageConfig;
import com.mitocode.exception.ResponseExceptionHandler;
import com.mitocode.model.Medic;
import com.mitocode.model.Specialty;
import com.mitocode.repository.IMedicRepo;
import com.mitocode.repository.ISpecialtyRepo;
import com.mitocode.service.impl.MedicServiceImpl;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//Tomcat real en un puerto aleatorio: MockMvc no aplica los limites de multipart, y aqui se prueba tambien el 413 de Tomcat.
//Supabase es un servidor HTTP local que registra las peticiones. Sin base de datos: los repositorios son mock.
//No prueba el bucket real ni la tabla real.
@SpringBootTest(classes = MedicPhotoUploadTest.TestApp.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MedicPhotoUploadTest {

    //@Configuration y no @TestConfiguration: con solo @TestConfiguration Spring Boot cargaria ademas la aplicacion completa
    @Configuration
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"
    })
    @Import({MedicContoller.class, MedicServiceImpl.class, MapperConfig.class, MessageConfig.class, ResponseExceptionHandler.class})
    static class TestApp {
    }

    private record StoredObject(String path, String authorization, String apikey, String contentType, byte[] body) {
    }

    private record Part(String name, String filename, String contentType, byte[] body) {
    }

    private static final String KEY = "test-service-role-key";
    private static final String BUCKET = "test-bucket";
    private static final String BOUNDARY = "medic-photo-boundary";
    private static final String STORED_URL = "http://mail.com/juan.png";
    private static final Specialty CARDIOLOGY = new Specialty(2, "Cardiology", "Heart");
    private static final String MEDIC_JSON = """
            {"idSpecialty":2,"primaryName":"Juan","surname":"Perez","cmpMedic":"CMP-12345"}
            """;
    private static final String MEDIC_WITH_PHOTO_JSON = """
            {"idSpecialty":2,"primaryName":"Juan","surname":"Perez","cmpMedic":"CMP-12345","photo":"http://mail.com/juan.png"}
            """;

    private static final List<StoredObject> STORED = new CopyOnWriteArrayList<>();
    private static volatile int supabaseStatus = 200;
    private static final HttpServer SUPABASE = startSupabase();

    private static HttpServer startSupabase() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                STORED.add(new StoredObject(
                        exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("Authorization"),
                        exchange.getRequestHeaders().getFirst("apikey"),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        exchange.getRequestBody().readAllBytes()));
                exchange.sendResponseHeaders(supabaseStatus, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @DynamicPropertySource
    static void supabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("supabase.url", () -> "http://localhost:" + SUPABASE.getAddress().getPort());
        registry.add("supabase.service-role-key", () -> KEY);
        registry.add("supabase.storage.bucket", () -> BUCKET);
    }

    @AfterAll
    static void stopSupabase() {
        SUPABASE.stop(0);
    }

    @Value("${local.server.port}")
    private int port;

    @MockitoBean
    private IMedicRepo repo;

    @MockitoBean
    private ISpecialtyRepo specialtyRepo;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @BeforeEach
    void setUp() {
        STORED.clear();
        supabaseStatus = 200;
        when(specialtyRepo.findById(2)).thenReturn(Optional.of(CARDIOLOGY));
        when(repo.findById(1)).thenReturn(Optional.of(new Medic(1, CARDIOLOGY, "Juan", "Perez", "CMP-12345", STORED_URL)));
        when(repo.save(any(Medic.class))).thenAnswer(call -> {
            Medic medic = call.getArgument(0);
            if (medic.getIdMedic() == null) {
                medic.setIdMedic(7);
            }
            return medic;
        });
    }

    //Lo que produce el FormData del navegador: un Blob viaja con filename="blob"
    private static Part medicPart(String json) {
        return new Part("medic", "blob", "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static Part filePart(String filename, String contentType, int size) {
        return new Part("file", filename, contentType, new byte[size]);
    }

    private static byte[] multipartBody(Part... parts) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Part part : parts) {
            String filename = part.filename() == null ? "" : "; filename=\"" + part.filename() + "\"";
            body.writeBytes(("--" + BOUNDARY + "\r\n"
                    + "Content-Disposition: form-data; name=\"" + part.name() + "\"" + filename + "\r\n"
                    + "Content-Type: " + part.contentType() + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.writeBytes(part.body());
            body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return body.toByteArray();
    }

    private HttpResponse<String> send(String method, String path, String contentType, byte[] body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", contentType)
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(String method, String path, Part... parts) throws Exception {
        return send(method, path, "multipart/form-data; boundary=" + BOUNDARY, multipartBody(parts));
    }

    private Medic savedMedic() {
        ArgumentCaptor<Medic> captor = ArgumentCaptor.forClass(Medic.class);
        verify(repo).save(captor.capture());
        return captor.getValue();
    }

    private void assertNothingStored() {
        assertThat(STORED).isEmpty();
        verify(repo, never()).save(any(Medic.class));
    }

    @Test
    void createWithFileStoresTheObjectAndPersistsItsPublicUrl() throws Exception {
        Part file = new Part("file", "juan.png", "image/png", "contenido-png".getBytes(StandardCharsets.UTF_8));

        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), file);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.headers().firstValue("Location")).get().asString().endsWith("/v1/medics/7");

        assertThat(STORED).hasSize(1);
        StoredObject object = STORED.getFirst();
        assertThat(object.path()).matches("/storage/v1/object/" + BUCKET + "/medics/[0-9a-f-]{36}\\.png");
        assertThat(object.authorization()).isEqualTo("Bearer " + KEY);
        assertThat(object.apikey()).isEqualTo(KEY);
        assertThat(object.contentType()).isEqualTo("image/png");
        assertThat(object.body()).isEqualTo(file.body());

        String objectName = object.path().substring(("/storage/v1/object/" + BUCKET + "/").length());
        assertThat(savedMedic().getPhotoUrl()).isEqualTo(
                "http://localhost:" + SUPABASE.getAddress().getPort() + "/storage/v1/object/public/" + BUCKET + "/" + objectName);
    }

    @Test
    void createWithoutFileLeavesPhotoUrlEmptyAndDoesNotCallSupabase() throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(STORED).isEmpty();
        assertThat(savedMedic().getPhotoUrl()).isNull();
    }

    //Tambien cubre el cliente que envia la parte JSON sin filename (por ejemplo Postman)
    @Test
    void updateWithoutFilePreservesTheExistingPhoto() throws Exception {
        Part medic = new Part("medic", null, "application/json", MEDIC_WITH_PHOTO_JSON.getBytes(StandardCharsets.UTF_8));

        HttpResponse<String> response = send("PUT", "/v1/medics/1", medic);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"photo\":\"" + STORED_URL + "\"");
        assertThat(STORED).isEmpty();
        assertThat(savedMedic().getPhotoUrl()).isEqualTo(STORED_URL);
    }

    @Test
    void updateWithFileReplacesTheStoredUrl() throws Exception {
        HttpResponse<String> response = send("PUT", "/v1/medics/1", medicPart(MEDIC_WITH_PHOTO_JSON), filePart("nueva.webp", "image/webp", 10));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(STORED).hasSize(1);
        Medic saved = savedMedic();
        assertThat(saved.getIdMedic()).isEqualTo(1);
        assertThat(saved.getPhotoUrl()).isNotEqualTo(STORED_URL).endsWith(".webp").contains("/storage/v1/object/public/" + BUCKET + "/medics/");
        assertThat(response.body()).contains(saved.getPhotoUrl());
    }

    //El nombre original nunca llega al objeto: la extension sale del content type
    @Test
    void objectNameIgnoresTheOriginalFilename() throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("../../evil.php", "IMAGE/JPEG; charset=UTF-8", 10));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(STORED.getFirst().path()).matches("/storage/v1/object/" + BUCKET + "/medics/[0-9a-f-]{36}\\.jpg");
        assertThat(STORED.getFirst().contentType()).isEqualTo("image/jpeg");
    }

    //image/svg+xml no entra: en un bucket publico un SVG puede ejecutar scripts
    @ParameterizedTest
    @ValueSource(strings = {"application/pdf", "text/html", "image/svg+xml"})
    void nonAllowedFileIsRejected(String contentType) throws Exception {
        //El nombre .png no sirve de nada: se valida el content type
        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("foto.png", contentType, 10));

        assertThat(response.statusCode()).isEqualTo(415);
        assertThat(response.body()).contains("ONLY JPEG, PNG, GIF OR WEBP IMAGES ARE ALLOWED").contains("/v1/medics");
        assertNothingStored();
    }

    @Test
    void fileExactlyAtTheLimitIsAccepted() throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("foto.png", "image/png", 2 * 1024 * 1024));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(STORED).hasSize(1);
    }

    //2MB + 1 supera solo max-file-size; 5MB supera tambien max-request-size y 15MB obliga a Tomcat a drenar el cuerpo
    @ParameterizedTest
    @ValueSource(ints = {2 * 1024 * 1024 + 1, 5 * 1024 * 1024, 15 * 1024 * 1024})
    void fileAboveTheLimitIsRejectedWithTheStandardError(int size) throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("foto.png", "image/png", size));

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.body()).contains("\"message\":\"FILE SIZE EXCEEDS THE ALLOWED LIMIT\"").contains("/v1/medics").contains("dateTime");
        assertNothingStored();
    }

    @Test
    void medicPartThatIsNotJsonIsRejectedAsUnsupportedMediaType() throws Exception {
        Part medic = new Part("medic", null, "text/plain", MEDIC_JSON.getBytes(StandardCharsets.UTF_8));

        HttpResponse<String> response = send("POST", "/v1/medics", medic);

        assertThat(response.statusCode()).isEqualTo(415);
        assertNothingStored();
    }

    @Test
    void plainJsonRequestIsRejectedAsUnsupportedMediaType() throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", "application/json", MEDIC_JSON.getBytes(StandardCharsets.UTF_8));

        assertThat(response.statusCode()).isEqualTo(415);
        assertNothingStored();
    }

    @Test
    void missingMedicPartIsABadRequest() throws Exception {
        HttpResponse<String> response = send("POST", "/v1/medics", filePart("foto.png", "image/png", 10));

        assertThat(response.statusCode()).isEqualTo(400);
        assertNothingStored();
    }

    @Test
    void truncatedMultipartIsABadRequest() throws Exception {
        //Sin el boundary de cierre: Tomcat no puede interpretar el cuerpo
        String truncated = "--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"medic\"\r\n\r\nincompleto";

        HttpResponse<String> response = send("POST", "/v1/medics", "multipart/form-data; boundary=" + BOUNDARY, truncated.getBytes(StandardCharsets.UTF_8));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("INVALID MULTIPART REQUEST");
        assertNothingStored();
    }

    @Test
    void invalidMedicDoesNotUploadThePhoto() throws Exception {
        String invalid = MEDIC_JSON.replace("Juan", "J");

        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(invalid), filePart("foto.png", "image/png", 10));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("primaryName");
        assertNothingStored();
    }

    @Test
    void updateOfMissingMedicDoesNotUploadThePhoto() throws Exception {
        when(repo.findById(99)).thenReturn(Optional.empty());

        HttpResponse<String> response = send("PUT", "/v1/medics/99", medicPart(MEDIC_JSON), filePart("foto.png", "image/png", 10));

        assertThat(response.statusCode()).isEqualTo(404);
        assertNothingStored();
    }

    @Test
    void nonExistentSpecialtyDoesNotUploadThePhoto() throws Exception {
        when(specialtyRepo.findById(2)).thenReturn(Optional.empty());

        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("foto.png", "image/png", 10));

        assertThat(response.statusCode()).isEqualTo(404);
        assertNothingStored();
    }

    @Test
    void supabaseFailureReturnsBadGatewayAndSavesNothing() throws Exception {
        supabaseStatus = 500;

        HttpResponse<String> response = send("POST", "/v1/medics", medicPart(MEDIC_JSON), filePart("foto.png", "image/png", 10));

        assertThat(response.statusCode()).isEqualTo(502);
        assertThat(response.body()).contains("PHOTO UPLOAD FAILED").doesNotContain(KEY);
        verify(repo, never()).save(any(Medic.class));
    }
}
