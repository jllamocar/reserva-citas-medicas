package com.mitocode.repository;

import com.mitocode.model.User;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IUserRepo extends IGenericRepo<User, Integer> {

    //El sub del JWT de Supabase: une el token con el usuario local (el email puede cambiar, el sub no)
    User findOneBySupabaseUserId(String supabaseUserId);

    User findOneByUsername(String username);

    boolean existsByUsername(String username);

    //data.sql inserta ids explicitos: la secuencia IDENTITY no avanza, por eso el id se calcula aqui
    @Query(value = "select coalesce(max(id_user), 0) + 1 from user_data", nativeQuery = true)
    Integer getNextId();

    //Insert nativo: con un id asignado, save() haria merge sobre una fila inexistente y Hibernate lo rechaza
    @Modifying
    @Query(value = "insert into user_data(id_user, username, supabase_user_id, enabled) values (:idUser, :username, :supabaseUserId, :enabled)", nativeQuery = true)
    int insertUser(@Param("idUser") Integer idUser,
                   @Param("username") String username,
                   @Param("supabaseUserId") String supabaseUserId,
                   @Param("enabled") boolean enabled);

    @Modifying
    @Query(value = "insert into user_role(id_user, id_role) values (:idUser, :idRole)", nativeQuery = true)
    int insertUserRole(@Param("idUser") Integer idUser, @Param("idRole") Integer idRole);
}
