package com.mitocode.service.impl;

import com.mitocode.exception.InvalidPhotoException;
import com.mitocode.exception.ModelNotFoundException;
import com.mitocode.exception.PhotoUploadException;
import com.mitocode.model.Medic;
import com.mitocode.model.Specialty;
import com.mitocode.repository.IGenericRepo;
import com.mitocode.repository.IMedicRepo;
import com.mitocode.repository.ISpecialtyRepo;
import com.mitocode.service.IMedicService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MedicServiceImpl extends CRUDImpl<Medic, Integer> implements IMedicService {

    //Lista blanca: la extension sale del content type, nunca del nombre original del archivo.
    //SVG queda fuera a proposito: el bucket es publico y un SVG puede ejecutar scripts
    private static final Map<String, String> PHOTO_EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/gif", "gif",
            "image/webp", "webp"
    );

    private final IMedicRepo repo;
    private final ISpecialtyRepo specialtyRepo;
    private final RestClient restClient = RestClient.create();

    @Value("${supabase.url}")
    private String supabaseUrl;

    //Solo existe en el servidor: nunca se registra en logs ni se envia al frontend
    @Value("${supabase.key}")
    private String serviceRoleKey;

    @Value("${supabase.bucket}")
    private String bucket;

    @Value("2MB")
    private DataSize maxPhotoSize;

    @Override
    protected IGenericRepo<Medic, Integer> getRepo() {
        return repo;
    }

    @Override
    public Medic save(Medic medic) throws Exception {
        medic.setSpecialty(findSpecialty(medic));
        return super.save(medic);
    }

    @Override
    public Medic update(Integer id, Medic medic) throws Exception {
        medic.setSpecialty(findSpecialty(medic));
        return super.update(id, medic);
    }

    @Override
    public Medic save(Medic medic, MultipartFile file) throws Exception {
        validatePhoto(file);
        medic.setSpecialty(findSpecialty(medic));
        uploadPhoto(medic, file);
        return super.save(medic);
    }

    @Override
    public Medic update(Integer id, Medic medic, MultipartFile file) throws Exception {
        validatePhoto(file);
        medic.setSpecialty(findSpecialty(medic));
        //Se valida el id antes de subir para no dejar en el bucket una foto sin medico
        var _ = this.findById(id);
        uploadPhoto(medic, file);
        return super.update(id, medic);
    }

    //Valida que la especialidad exista y retorna la entidad administrada (evita error de FK -> 500)
    private Specialty findSpecialty(Medic medic) {
        Integer idSpecialty = medic.getSpecialty() == null ? null : medic.getSpecialty().getIdSpecialty();
        if (idSpecialty == null) {
            throw new ModelNotFoundException("SPECIALTY ID NOT FOUND: " + idSpecialty);
        }
        return specialtyRepo.findById(idSpecialty)
                .orElseThrow(() -> new ModelNotFoundException("SPECIALTY ID NOT FOUND: " + idSpecialty));
    }

    private boolean hasPhoto(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    //Sin los parametros del header, por ejemplo "image/png; charset=UTF-8" -> "image/png"
    private String photoContentType(MultipartFile file) {
        String contentType = file.getContentType();
        return contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }

    private void validatePhoto(MultipartFile file) {
        if (!hasPhoto(file)) {
            return;
        }
        if (!PHOTO_EXTENSIONS.containsKey(photoContentType(file))) {
            throw new InvalidPhotoException("ONLY JPEG, PNG, GIF OR WEBP IMAGES ARE ALLOWED");
        }
        if (file.getSize() > maxPhotoSize.toBytes()) {
            throw new MaxUploadSizeExceededException(maxPhotoSize.toBytes());
        }
    }

    //Sin archivo, photoUrl conserva el valor que llego en MedicDTO.photo
    private void uploadPhoto(Medic medic, MultipartFile file) {
        if (!hasPhoto(file)) {
            return;
        }

        String contentType = photoContentType(file);
        String objectName = "medics/" + UUID.randomUUID() + "." + PHOTO_EXTENSIONS.get(contentType);

        try {
            restClient.post()
                    .uri(supabaseUrl + "/storage/v1/object/" + bucket + "/" + objectName)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(file.getBytes())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException | IOException ex) {
            log.error("No se pudo subir la foto {} a Supabase: {}", objectName, ex.getMessage());
            throw new PhotoUploadException("PHOTO UPLOAD FAILED");
        }

        medic.setPhotoUrl(supabaseUrl + "/storage/v1/object/public/" + bucket + "/" + objectName);
    }

    // Extension del nombre original; si no hay, se toma del content type (image/png -> png)
    private String resolveExtension(MultipartFile file) {
        String ext = StringUtils.getFilenameExtension(file.getOriginalFilename());
        if (!StringUtils.hasText(ext)) {
            ext = file.getContentType().substring(file.getContentType().indexOf('/') + 1);
        }
        ext = ext.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return ext.isEmpty() ? "img" : ext;
    }

    @Override
    public List<Medic> findMedicByFirstNameOrLastName(String fullName) {
        return repo.findByFirstNameOrLastNameContainsIgnoreCase(fullName, fullName);
    }
}
