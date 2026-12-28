import { DatePipe } from '@angular/common';
import { afterNextRender, Component, computed, effect, ElementRef, inject, Injector, viewChild } from '@angular/core';
import { FormField, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { DateAdapter, MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerIntl, MatDatepickerModule } from '@angular/material/datepicker';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorIntl, MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { Consult } from '../../model/consult';
import { ConsultSearchStore } from '../../store/consult-search.store';
import { DayFirstDateAdapter } from '../consult-design/day-first-date.adapter';
import { SpanishDatepickerIntl } from '../consult-design/spanish-datepicker-intl';
import { ConsultSearchForm } from '../forms/consult-search.form';
import { ConsultDetailsDialogComponent } from './consult-details-dialog.component';
import { SpanishPaginatorIntl } from './spanish-paginator-intl';

@Component({
  // lang: index.html declara en y los mensajes estan en espanol; lo que la plantilla pide en ingles lleva su propio lang
  host: { lang: 'es' },
  imports: [
    DatePipe,
    FormField,
    MatButtonModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatTableModule,
    MatTabsModule
  ],
  providers: [
    ConsultSearchForm,
    ConsultSearchStore,
    provideNativeDateAdapter(),
    { provide: DateAdapter, useClass: DayFirstDateAdapter },
    { provide: MAT_DATE_LOCALE, useValue: 'es-PE' },
    { provide: MatDatepickerIntl, useClass: SpanishDatepickerIntl },
    { provide: MatPaginatorIntl, useClass: SpanishPaginatorIntl }
  ],
  selector: 'app-consult-search',
  styleUrl: './consult-search.component.css',
  templateUrl: './consult-search.component.html',
})
export class ConsultSearchComponent {

  protected readonly searchForm = inject(ConsultSearchForm);
  protected readonly searchStore = inject(ConsultSearchStore);

  private readonly injector = inject(Injector);
  private readonly dialog = inject(MatDialog);

  protected readonly dataSource = new MatTableDataSource<Consult>();
  protected readonly displayedColumns = ['patient', 'medic', 'consultDate', 'actions'];
  protected readonly pageSize = 10;
  protected readonly $paginator = viewChild(MatPaginator);
  private readonly $fromInput = viewChild<ElementRef<HTMLInputElement>>('fromInput');
  private readonly $toInput = viewChild<ElementRef<HTMLInputElement>>('toInput');

  // La region role="status" esta siempre en el DOM: asi el lector anuncia cada cambio de estado
  protected readonly $status = computed(() => {
    if (!this.searchStore.$searched() || this.searchStore.$searchError()) return '';
    if (this.searchStore.$loading()) return 'Buscando consultas…';

    const total = this.searchStore.$consults().length;
    if (total === 0) return 'No se encontraron consultas con estos filtros.';
    return total === 1 ? '1 consulta encontrada' : `${total} consultas encontradas`;
  });

  constructor(){
    this.setupTableEffect();
  }

  private setupTableEffect(){
    effect(()=>{
      this.dataSource.data = this.searchStore.$consults();
      this.dataSource.paginator = this.$paginator();
    });
  }

  viewDetails(consult: Consult) {
    this.dialog.open(ConsultDetailsDialogComponent, { data: consult, width: '480px' });
  }

  searchByPatient() {
    this.searchStore.search(this.searchForm.patientValue());
  }

  searchByDates() {
    if (this.searchForm.$datesForm().invalid()) this.focusFirstInvalidDate();

    // submit marca los campos como tocados (muestra los errores) y solo ejecuta la accion si el formulario es valido
    submit(this.searchForm.$datesForm, async () => {
      this.searchStore.search(this.searchForm.datesValue());
    });
  }

  // El mensaje de error es un hint: mover el foco lo vuelve perceptible para un lector de pantalla
  private focusFirstInvalidDate() {
    const fromFirst = this.searchForm.$datesForm.from().invalid() && !this.searchForm.$rangeInvalid();
    const input = fromFirst ? this.$fromInput() : this.$toInput();
    afterNextRender(() => input?.nativeElement.focus(), { injector: this.injector });
  }

}
