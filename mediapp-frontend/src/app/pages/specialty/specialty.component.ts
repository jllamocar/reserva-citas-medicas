import { Component, effect, inject, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { RouterLink, RouterOutlet } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { Specialty } from '../../model/specialty';
import { NotificationService } from '../../services/notification.service';
import { SpecialtyService } from '../../services/specialty.service';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { SpecialtyStore } from '../../store/specialty.store';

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
  providers: [SpecialtyStore],
  selector: 'app-specialty',
  styleUrl: './specialty.component.css',
  templateUrl: './specialty.component.html',
})
export class SpecialtyComponent {

  private readonly specialtyService = inject(SpecialtyService);
  private readonly specialtyStore = inject(SpecialtyStore);
  private readonly notificationService = inject(NotificationService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);

  protected readonly $specialties = this.specialtyStore.$specialties;
  protected readonly $error = this.specialtyStore.$error;

  protected readonly dataSource = new MatTableDataSource<Specialty>();
  protected readonly displayedColumns: string[] = ['idSpecialty', 'nameSpecialty', 'descriptionSpecialty', 'actions'];
  protected readonly $paginator = viewChild(MatPaginator);
  protected readonly $sort = viewChild(MatSort);

  constructor(){
    this.setupTableEffect();
    this.setupNotificationEffect();
  }

  private setupTableEffect(){
    effect(()=>{
      this.dataSource.data = this.$specialties();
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

  delete(idSpecialty: number){
    // Escape y clic en el fondo emiten undefined: solo true confirma
    this.dialog.open(ConfirmDialogComponent).afterClosed().pipe(
      filter(confirmed => confirmed === true),
      switchMap(()=> this.specialtyService.delete(idSpecialty))
    ).subscribe({
      next: ()=>{
        this.specialtyStore.reload();
        this.notificationService.notify('DELETED');
      },
      error: ()=> this.notificationService.notify('COULD NOT DELETE')
    });
  }

  applyFilter(event: Event){
    const filterValue = (event.target as HTMLInputElement).value;
    this.dataSource.filter = filterValue.trim().toLowerCase();
    this.dataSource.paginator?.firstPage();
  }
}
