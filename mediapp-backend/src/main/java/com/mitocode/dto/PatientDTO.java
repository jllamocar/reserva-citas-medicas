package com.mitocode.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PatientDTO {

    private Integer idPatient;

    @NotNull
    @Size(min = 3, max = 70)
    private String firstName;

    @NotNull
    @Size(min = 3, max = 70)
    private String lastName;

    //DNI de 8 digitos
    @NotNull
    @Size(min = 8, max = 8)
    private String dni;

    @Size(max = 150)
    private String address;

    //Telefono de 9 digitos
    @NotNull
    @Size(min = 9, max = 9)
    private String phone;

    @Email
    @Size(max = 55)
    private String email;

}
