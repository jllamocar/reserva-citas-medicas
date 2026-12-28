import { Component, effect, inject, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { RouterLink, RouterOutlet } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { Patient } from '../../model/patient';
import { NotificationService } from '../../services/notification.service';
import { PatientService } from '../../services/patient.service';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { PatientStore } from '../../store/patient.store';

@Component({
  imports: [
    MatTableModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatPaginatorModule,
    MatSortModule,
    MatIconModule,
    RouterOutlet,
    RouterLink,
    MatSnackBarModule
  ],
  providers: [PatientStore],
  selector: 'app-patient',
  styleUrl: './patient.component.css',
  templateUrl: './patient.component.html',
})
export class PatientComponent {

  private readonly patientService = inject(PatientService);
  private readonly patientStore = inject(PatientStore);
  private readonly notificationService = inject(NotificationService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);

  protected readonly $patients = this.patientStore.$patients;
  protected readonly $error = this.patientStore.$error;

  protected readonly dataSource = new MatTableDataSource<Patient>();
  protected readonly displayedColumns: string[] = ['idPatient', 'firstName', 'lastName', 'dni', 'phone', 'email', 'actions'];
  //protected readonly $paginator = viewChild(MatPaginator);
  protected readonly $sort = viewChild(MatSort);

  protected $pageRequest = this.patientStore.$pageRequest;
  protected $totalElements = this.patientStore.$totalElements;

  constructor(){
    this.setupFilter();
    this.setupTableEffect();
    this.setupNotificationEffect();
  }

  // El filtro por defecto busca en todas las propiedades, incluida address, que no se muestra en la tabla
  private setupFilter(){
    this.dataSource.filterPredicate = (patient, filterValue) =>
      [patient.idPatient, patient.firstName, patient.lastName, patient.dni, patient.phone, patient.email]
        .some(value => String(value ?? '').toLowerCase().includes(filterValue));
  }

  private setupTableEffect(){
    effect(()=>{
      this.dataSource.data = this.$patients();
      //this.dataSource.paginator = this.$paginator();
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

  delete(idPatient: number){
    // Escape y clic en el fondo emiten undefined: solo true confirma
    this.dialog.open(ConfirmDialogComponent).afterClosed().pipe(
      filter(confirmed => confirmed === true),
      switchMap(()=> this.patientService.delete(idPatient))
    ).subscribe({
      next: ()=>{
        this.patientStore.reload();
        this.notificationService.notify('DELETED');
      },
    });
  }

  applyFilter(event: Event){
    const filterValue = (event.target as HTMLInputElement).value;
    this.dataSource.filter = filterValue.trim().toLowerCase();
    this.dataSource.paginator?.firstPage();
  }

  changePage(e: PageEvent){
    this.patientStore.change(e.pageIndex, e.pageSize);
  }

}
