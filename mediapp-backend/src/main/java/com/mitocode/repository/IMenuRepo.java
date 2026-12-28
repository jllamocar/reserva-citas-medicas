package com.mitocode.repository;

import com.mitocode.model.Menu;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IMenuRepo extends IGenericRepo<Menu, Integer> {

    //Por username (email): se usa cuando la autenticacion no viene de un JWT
    @Query(value = """
            select distinct m.* from menu_role mr
            inner join user_role ur on ur.id_role = mr.id_role
            inner join menu m on m.id_menu = mr.id_menu
            inner join user_data u on u.id_user = ur.id_user
            where u.username = :username and u.enabled = true
            order by m.id_menu
            """, nativeQuery = true)
    List<Menu> getMenusByUsername(@Param("username") String username);

    //Por el sub del token. distinct: un usuario con dos roles que comparten opcion la veria dos veces
    @Query(value = """
            select distinct m.* from menu_role mr
            inner join user_role ur on ur.id_role = mr.id_role
            inner join menu m on m.id_menu = mr.id_menu
            inner join user_data u on u.id_user = ur.id_user
            where u.supabase_user_id = :supabaseUserId and u.enabled = true
            order by m.id_menu
            """, nativeQuery = true)
    List<Menu> getMenusBySupabaseUserId(@Param("supabaseUserId") String supabaseUserId);
}
