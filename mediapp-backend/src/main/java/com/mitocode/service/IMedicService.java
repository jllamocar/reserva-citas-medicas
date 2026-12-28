package com.mitocode.service;

import com.mitocode.model.Medic;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IMedicService extends ICRUD<Medic, Integer> {

    Medic save(Medic medic, MultipartFile file) throws Exception;
    Medic update(Integer id, Medic medic, MultipartFile file) throws Exception;
    List<Medic> findMedicByFirstNameOrLastName(String fullName);
}
