package com.mitocode.repository;

import com.mitocode.model.Exam;

import java.util.List;

public interface IExamRepo extends IGenericRepo<Exam, Integer> {

//    Exam findById(Integer idExam);
    List<Exam> findByNameContainsIgnoreCase(String name);
    List<Exam> findByDescriptionContainsIgnoreCase(String description);

}
