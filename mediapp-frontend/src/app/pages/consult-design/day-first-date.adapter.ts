import { Injectable } from '@angular/core';
import { NativeDateAdapter } from '@angular/material/core';

const DAY_FIRST = /^(\d{1,2})[/.-](\d{1,2})[/.-](\d{2}|\d{4})$/;

// NativeDateAdapter usa Date.parse, que lee 4/11/2026 como 11 de abril aunque el locale sea es-PE.
// Tambien acepta 4-11-2026, 4.11.2026 y anio corto: 4/11/26 no debe llegar a Date.parse
@Injectable()
export class DayFirstDateAdapter extends NativeDateAdapter {

  override parse(value: unknown): Date | null {
    const match = typeof value === 'string' ? DAY_FIRST.exec(value.trim()) : null;
    if (!match) return super.parse(value);

    const [day, month, year] = match.slice(1).map(Number);
    const date = new Date(year < 100 ? 2000 + year : year, month - 1, day);

    // new Date desborda fechas imposibles: 31/02 se volveria 3 de marzo
    return date.getMonth() === month - 1 ? date : this.invalid();
  }

}
