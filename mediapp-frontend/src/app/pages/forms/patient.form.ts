import { Service, signal } from '@angular/core';
import { disabled, email, form, maxLength, minLength, required } from '@angular/forms/signals';
import { Patient } from '../../model/patient';

const emptyPatient = (): Patient => ({
  idPatient: null,
  firstName: '',
  lastName: '',
  dni: '',
  address: '',
  phone: '',
  email: ''
});

// Las reglas replican PatientDTO: required = @NotNull, minLength/maxLength = @Size, email = @Email
@Service({ autoProvided: false })
export class PatientForm {

  readonly $model = signal<Patient>(emptyPatient());

  readonly $form = form(this.$model, (path) => {

    disabled(path.idPatient);

    required(path.firstName);
    minLength(path.firstName, 3);
    maxLength(path.firstName, 70);

    required(path.lastName);
    minLength(path.lastName, 3);
    maxLength(path.lastName, 70);

    required(path.dni);
    minLength(path.dni, 8);
    maxLength(path.dni, 8);

    maxLength(path.address, 150);

    required(path.phone);
    minLength(path.phone, 9);
    maxLength(path.phone, 9);

    email(path.email);
    maxLength(path.email, 55);

  });

  readonly isInvalid = () => this.$form().invalid();

  path(patient: Patient) {
    // PatientDTO usa NON_NULL: un opcional sin valor no llega en el JSON, y Signal Forms necesita el campo en el modelo
    this.$model.set({ ...patient, address: patient.address ?? '', email: patient.email ?? '' });
  }

  value(): Patient {
    // Un opcional vacio se envia como null para no guardar cadenas vacias en la base de datos
    const patient = this.$model();
    return { ...patient, address: patient.address || null, email: patient.email || null };
  }

  reset() {
    this.$form().reset();
  }

}
