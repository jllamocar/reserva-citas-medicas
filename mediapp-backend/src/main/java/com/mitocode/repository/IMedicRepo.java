package com.mitocode.repository;

import com.mitocode.model.Medic;

import java.util.List;

public interface IMedicRepo extends IGenericRepo<Medic, Integer> {
    List<Medic> findByFirstNameOrLastNameContainsIgnoreCase(String firstName, String lastName);
}
