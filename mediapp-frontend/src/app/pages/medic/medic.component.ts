import { Component, computed, effect, inject, Injector, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { filter, switchMap } from 'rxjs';
import { Medic } from '../../model/medic';
import { MedicService } from '../../services/medic.service';
import { NotificationService } from '../../services/notification.service';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { MedicStore } from '../../store/medic.store';
import { SpecialtyStore } from '../../store/specialty.store';
import { MedicEditComponent } from './medic-edit/medic-edit.component';

// MedicDTO solo trae idSpecialty: la fila agrega el valor que se muestra en la columna de especialidad
type MedicRow = Medic & { specialtyName: string };

@Component({
  imports: [
    MatTableModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatPaginatorModule,
    MatSortModule,
    MatIconModule,
    MatSnackBarModule
  ],
  // SpecialtyStore se comparte con el formulario del dialogo para no pedir la lista dos veces
  providers: [MedicStore, SpecialtyStore],
  selector: 'app-medic',
  styleUrl: './medic.component.css',
  templateUrl: './medic.component.html',
})
export class MedicComponent {

  private readonly medicService = inject(MedicService);
  private readonly medicStore = inject(MedicStore);
  private readonly specialtyStore = inject(SpecialtyStore);
  private readonly notificationService = inject(NotificationService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly injector = inject(Injector);

  protected readonly $error = this.medicStore.$error;

  // El nombre queda en la fila para que el filtro y el orden usen el mismo valor que se muestra
  private readonly $rows = computed<MedicRow[]>(()=>{
    const names = new Map(this.specialtyStore.$specialties().map(specialty => [specialty.idSpecialty, specialty.nameSpecialty]));
    return this.medicStore.$medics().map(medic => ({
      ...medic,
      specialtyName: names.get(medic.idSpecialty) ?? String(medic.idSpecialty)
    }));
  });

  protected readonly dataSource = new MatTableDataSource<MedicRow>();
  protected readonly displayedColumns: string[] = ['idMedic', 'photo', 'specialtyName', 'primaryName', 'surname', 'cmpMedic', 'actions'];
  protected readonly $paginator = viewChild(MatPaginator);
  protected readonly $sort = viewChild(MatSort);

  constructor(){
    this.setupFilter();
    this.setupTableEffect();
    this.setupNotificationEffect();
  }

  // El filtro por defecto busca en todas las propiedades, incluidas photo e idSpecialty, que no se muestran en la tabla
  private setupFilter(){
    this.dataSource.filterPredicate = (medic, filterValue) =>
      [medic.idMedic, medic.specialtyName, medic.primaryName, medic.surname, medic.cmpMedic]
        .some(value => String(value ?? '').toLowerCase().includes(filterValue));
  }

  private setupTableEffect(){
    effect(()=>{
      this.dataSource.data = this.$rows();
      this.dataSource.paginator = this.$paginator();
      this.dataSource.sort = this.$sort();
    });
  }

  private setupNotificationEffect(){
    effect(()=>{
      const message = this.notificationService.$message();
      if(message){
        this.snackBar.open(message, 'INFO', { duration: 3000, horizontalPosition: 'left', verticalPosition: 'top'});
        this.notificationService.clear();
      }
    });
  }

  openDialog(id: number | null = null){
    // El dialogo se crea en el overlay, fuera del arbol: sin este injector no resuelve MedicStore ni SpecialtyStore
    this.dialog.open(MedicEditComponent, { data: { id }, injector: this.injector, width: '560px', maxWidth: '95vw' });
  }

  delete(idMedic: number){
    // Escape y clic en el fondo emiten undefined: solo true confirma
    this.dialog.open(ConfirmDialogComponent).afterClosed().pipe(
      filter(confirmed => confirmed === true),
      switchMap(()=> this.medicService.delete(idMedic))
    ).subscribe({
      next: ()=>{
        this.medicStore.reload();
        this.notificationService.notify('DELETED');
      },
    });
  }

  applyFilter(event: Event){
    const filterValue = (event.target as HTMLInputElement).value;
    this.dataSource.filter = filterValue.trim().toLowerCase();
    this.dataSource.paginator?.firstPage();
  }
}
