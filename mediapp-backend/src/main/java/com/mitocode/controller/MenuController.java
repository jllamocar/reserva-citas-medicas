package com.mitocode.controller;

import com.mitocode.dto.MenuDTO;
import com.mitocode.service.IMenuService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/menus")
@RequiredArgsConstructor
public class MenuController {

    private final IMenuService service;
    private final ModelMapper defaultMapper;

    //POST sin cuerpo por convencion del proyecto. Sin token devuelve [] (usuario anonimo), no un error
    @PostMapping("/user")
    public ResponseEntity<List<MenuDTO>> getMenusByUser() {
        List<MenuDTO> menus = service.getMenusByUsername().stream()
                .map(menu -> defaultMapper.map(menu, MenuDTO.class))
                .toList();

        return ResponseEntity.ok(menus);
    }
}
