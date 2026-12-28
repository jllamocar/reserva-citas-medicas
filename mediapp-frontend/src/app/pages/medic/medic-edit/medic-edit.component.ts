import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject } from '@angular/core';
import { FormField, FormRoot } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Medic } from '../../../model/medic';
import { MedicService } from '../../../services/medic.service';
import { NotificationService } from '../../../services/notification.service';
import { MedicEditStore } from '../../../store/medic-edit.store';
import { MedicStore } from '../../../store/medic.store';
import { SpecialtyStore } from '../../../store/specialty.store';
import { MedicForm, PHOTO_TYPES } from '../../forms/medic.form';

@Component({
  imports: [
    FormRoot,
    FormField,
    MatInputModule,
    MatFormFieldModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatDialogModule
  ],
  selector: 'app-medic-edit',
  styleUrl: './medic-edit.component.css',
  templateUrl: './medic-edit.component.html',
  providers: [MedicForm, MedicEditStore]
})
export class MedicEditComponent {

  protected readonly medicForm = inject(MedicForm);
  protected readonly medicEditStore = inject(MedicEditStore);

  private readonly medicStore = inject(MedicStore);
  private readonly specialtyStore = inject(SpecialtyStore);
  private readonly medicService = inject(MedicService);

  private readonly dialogRef = inject(MatDialogRef<MedicEditComponent>);
  private readonly notificationService = inject(NotificationService);

  // Solo llega el id: la fila de la tabla trae specialtyName, que terminaria en el payload
  private readonly id = inject<{ id: number | null }>(MAT_DIALOG_DATA).id;

  protected readonly photoTypes = PHOTO_TYPES.join(',');
  protected readonly $specialties = this.specialtyStore.$specialties;
  protected readonly $specialtiesError = this.specialtyStore.$error;

  protected readonly isEdit = this.id !== null;

  constructor(){
    this.medicEditStore.setId(this.id);

    effect(()=>{
      const resource = this.medicEditStore.medicResource;
      if(resource.hasValue()){
        this.medicForm.path(resource.value());
      }
    });
  }

  operate(){
    if(this.medicForm.isInvalid()) return;

    const medic: Medic = this.medicForm.value();
    const file = this.medicForm.$file();

    const operation$ = this.isEdit ? this.medicService.updateWithPhoto(this.id, medic, file) : this.medicService.saveWithPhoto(medic, file);

    operation$.subscribe({
      next: ()=>{
        this.medicStore.reload();
        this.notificationService.notify(this.isEdit ? 'UPDATED' : 'CREATED');
        this.dialogRef.close();
      },
      // El backend responde con CustomErrorTemplate (por ejemplo 413, 415 o 502 al subir la foto)
      error: (error: HttpErrorResponse)=>{
        this.notificationService.notify(error.error?.message ?? 'ERROR');
      },
    });
  }

  onFileSelected(event: Event){
    const input = event.target as HTMLInputElement;
    this.medicForm.selectFile(input.files?.[0] ?? null);
    // Sin esto, elegir de nuevo el mismo archivo no dispara change
    input.value = '';
  }

}
