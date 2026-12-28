import { Service, signal } from '@angular/core';
import { disabled, form, maxLength, minLength, required } from '@angular/forms/signals';
import { Medic } from '../../model/medic';

const emptyMedic = (): Medic => ({
  idMedic: null,
  idSpecialty: null,
  primaryName: '',
  surname: '',
  cmpMedic: '',
  photo: ''
});

// Replican la validacion de MedicServiceImpl; el backend sigue siendo quien decide
export const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_PHOTO_SIZE = 2 * 1024 * 1024;

// Las reglas replican MedicDTO: required = @NotNull, minLength/maxLength = @Size
@Service({ autoProvided: false })
export class MedicForm {

  readonly $model = signal<Medic>(emptyMedic());

  // El archivo no es parte de Medic: viaja aparte en la peticion multipart
  readonly $file = signal<File | null>(null);
  readonly $fileError = signal('');

  readonly $form = form(this.$model, (path) => {

    disabled(path.idMedic);

    required(path.idSpecialty);

    required(path.primaryName);
    minLength(path.primaryName, 3);
    maxLength(path.primaryName, 70);

    required(path.surname);
    minLength(path.surname, 3);
    maxLength(path.surname, 70);

    required(path.cmpMedic);
    minLength(path.cmpMedic, 3);
    maxLength(path.cmpMedic, 12);

    maxLength(path.photo, 250);

  });

  readonly isInvalid = () => this.$form().invalid();

  path(medic: Medic) {
    // MedicDTO usa NON_NULL: photo sin valor no llega en el JSON, y Signal Forms necesita el campo en el modelo
    this.$model.set({ ...medic, photo: medic.photo ?? '' });
  }

  value(): Medic {
    // Un photo vacio se envia como null para no guardar cadenas vacias en la base de datos
    const medic = this.$model();
    return { ...medic, photo: medic.photo || null };
  }

  selectFile(file: File | null) {
    const error = this.fileError(file);
    this.$file.set(error ? null : file);
    this.$fileError.set(error);
  }

  private fileError(file: File | null) {
    if (!file) return '';
    if (!PHOTO_TYPES.includes(file.type)) return 'La foto debe ser una imagen JPEG, PNG, GIF o WEBP';
    if (file.size > MAX_PHOTO_SIZE) return 'La foto no debe superar los 2MB';
    return '';
  }

  reset() {
    this.$form().reset();
    this.selectFile(null);
  }

}
