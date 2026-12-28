import { Pipe, PipeTransform } from '@angular/core';

export type MedibotPart =
  | { type: 'text'; text: string }
  | { type: 'photo'; url: string; alt: string };

// Una linea "Foto: https://..." de la respuesta se muestra como imagen; el resto queda como texto
const PHOTO_LINE = /^\s*Foto:\s*(https:\/\/\S+)\s*$/;
// Linea anterior con el nombre del medico, para el texto alternativo de la imagen
// ("Nombre: X" en el listado de medicos, "Nombre del médico: X" en la consulta creada)
const NAME_LINE = /(?:^|\s)Nombre(?: del m[ée]dico)?:\s*(.+)$/;

@Pipe({ name: 'medibotParts' })
export class MedibotPartsPipe implements PipeTransform {

  transform(content: string): MedibotPart[] {
    const parts: MedibotPart[] = [];
    let buffer: string[] = [];
    let lastName = '';

    const flush = () => {
      if (buffer.length) {
        parts.push({ type: 'text', text: buffer.join('\n') });
        buffer = [];
      }
    };

    for (const line of content.split('\n')) {
      const name = NAME_LINE.exec(line);
      if (name) {
        lastName = name[1].trim();
      }

      const photo = PHOTO_LINE.exec(line);
      if (photo) {
        // La etiqueta "Foto:" no se muestra: solo la imagen
        flush();
        parts.push({ type: 'photo', url: photo[1], alt: lastName ? `Foto de ${lastName}` : 'Foto del médico' });
      } else {
        buffer.push(line);
      }
    }

    flush();
    return parts;
  }

}
