package com.mitocode.repository;

import com.mitocode.model.Role;

import java.util.Collection;
import java.util.List;

public interface IRoleRepo extends IGenericRepo<Role, Integer> {

    List<Role> findByNameIn(Collection<String> names);
}
