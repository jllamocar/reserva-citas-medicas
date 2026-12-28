import { Service, signal } from '@angular/core';
import { disabled, form, maxLength, pattern, required } from '@angular/forms/signals';
import { Specialty } from '../../model/specialty';

const NOT_BLANK = /\S/;

const emptySpecialty = (): Specialty => ({
  idSpecialty: null,
  nameSpecialty: '',
  descriptionSpecialty: ''
});

@Service({ autoProvided: false })
export class SpecialtyForm {

  readonly $model = signal<Specialty>(emptySpecialty());

  readonly $form = form(this.$model, (path) => {

    disabled(path.idSpecialty);

    required(path.nameSpecialty);
    pattern(path.nameSpecialty, NOT_BLANK);
    maxLength(path.nameSpecialty, 50);

    required(path.descriptionSpecialty);
    pattern(path.descriptionSpecialty, NOT_BLANK);
    maxLength(path.descriptionSpecialty, 150);

  });

  readonly isInvalid = () => this.$form().invalid();

  path(specialty: Specialty) {
    this.$model.set(specialty);
  }

  value() {
    return this.$model();
  }

  reset() {
    this.$form().reset();
  }

}
