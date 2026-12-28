package com.mitocode.service.impl;

import com.mitocode.exception.ModelNotFoundException;
import com.mitocode.repository.IGenericRepo;
import com.mitocode.service.ICRUD;

import java.lang.reflect.Method;
import java.util.List;

public abstract class CRUDImpl <T, ID> implements ICRUD<T, ID> {

    protected abstract IGenericRepo<T, ID> getRepo();

    @Override
    public T save(T t) throws Exception {
        //En un registro nuevo se ignora el id enviado por el cliente para forzar un INSERT
        //(evita que un id existente haga merge y sobrescriba la fila)
        String methodName = "setId" + t.getClass().getSimpleName();
        for (Method method : t.getClass().getMethods()) {
            if (method.getName().equals(methodName) && method.getParameterCount() == 1) {
                method.invoke(t, (Object) null);
                break;
            }
        }

        return getRepo().save(t);
    }

    @Override
    public T update(ID id, T t) throws Exception {
        //VALIDAR POR ID
        var _ = this.findById(id);

        //Para hacer dinamico usaremos el JAVA API Reflection
        String className = t.getClass().getSimpleName(); //Category, Client, Provider, Exam, etc.
        //La idea es realizar el setId + className
        String methodName = "setId" + className;
        Method setIdMthod = t.getClass().getMethod(methodName, id.getClass());
        setIdMthod.invoke(t, id);

        return getRepo().save(t);
    }

    @Override
    public List<T> findAll() throws Exception {
        return getRepo().findAll();
    }

    @Override
    public T findById(ID id) throws Exception {
        return getRepo().findById(id).orElseThrow(() -> new ModelNotFoundException("ID NOT FOUND: " + id));
    }

    @Override
    public void delete(ID id) throws Exception {
        var _ = this.findById(id);
        getRepo().deleteById(id);
    }
}
