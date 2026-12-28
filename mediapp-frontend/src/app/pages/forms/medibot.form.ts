import { inject, Service, signal } from '@angular/core';
import { disabled, form, maxLength, pattern, required } from '@angular/forms/signals';
import { MedibotStore } from '../../store/medibot.store';

// Al menos un caracter que no sea espacio: el backend valida message con @NotBlank
const NOT_BLANK = /\S/;

interface MedibotQuestion {
  message: string;
}

@Service({ autoProvided: false })
export class MedibotForm {

  // Mismo injector que el componente: MedibotStore se provee en MedibotComponent
  private readonly store = inject(MedibotStore);

  readonly $model = signal<MedibotQuestion>({ message: '' });

  // Las reglas replican MedibotRequestDTO: @NotBlank y @Size(max = 2000)
  readonly $form = form(this.$model, (path) => {
    required(path.message);
    pattern(path.message, NOT_BLANK);
    maxLength(path.message, 2000);
    // Mientras se espera la respuesta no se puede escribir
    disabled(path.message, { when: () => this.store.$loading() });
  });

  readonly isInvalid = () => this.$form().invalid();

  value() {
    return this.$model().message;
  }

  reset() {
    this.$model.set({ message: '' });
    this.$form().reset();
  }

}
