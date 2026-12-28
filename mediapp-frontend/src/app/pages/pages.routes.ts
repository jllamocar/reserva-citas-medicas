import { Routes } from '@angular/router';
import { ExamComponent } from './exam/exam.component';
import { ExamEditComponent } from './exam/exam-edit/exam-edit.component';
import { SpecialtyComponent } from './specialty/specialty.component';
import { SpecialtyEditComponent } from './specialty/specialty-edit/specialty-edit.component';
import { PatientComponent } from './patient/patient.component';
import { PatientEditComponent } from './patient/patient-edit/patient-edit.component';
import { MedicComponent } from './medic/medic.component';
import { ConsultDesignComponent } from './consult-design/consult-design.component';
import { ConsultSearchComponent } from './consult-search/consult-search.component';
import { ReportComponent } from './report/report.component';
import { ConsultWizardComponent } from './consult-wizard/consult-wizard.component';
import { DrugRagComponent } from './drug-rag/drug-rag.component';
import { DashboardComponent } from './dashboard/dashboard.component';
import { Not403Component } from './not-403/not-403.component';
import { certGuard } from '../guard/cert.guard';


// certGuard esta en todas las rutas salvo not-403, pero hoy devuelve true (ver guard/cert.guard.ts)
export const pagesRoutes: Routes = [
    { path: 'dashboard', component: DashboardComponent, canActivate: [certGuard] },

    { path: 'exam', component: ExamComponent, canActivate: [certGuard], children: [
        { path: 'new', component: ExamEditComponent},
        { path: 'edit/:id', component: ExamEditComponent},
    ]},

    { path: 'specialty', component: SpecialtyComponent, canActivate: [certGuard], children: [
        { path: 'new', component: SpecialtyEditComponent},
        { path: 'edit/:id', component: SpecialtyEditComponent},
    ]},

    { path: 'patient', component: PatientComponent, canActivate: [certGuard], children: [
        { path: 'new', component: PatientEditComponent},
        { path: 'edit/:id', component: PatientEditComponent},
    ]},

    { path: 'medic', component: MedicComponent, canActivate: [certGuard] },

    { path: 'consult-wizard', component: ConsultWizardComponent, canActivate: [certGuard] },

    { path: 'consult-wizard-design', component: ConsultDesignComponent, canActivate: [certGuard] },

    { path: 'search', component: ConsultSearchComponent, canActivate: [certGuard] },

    { path: 'report', component: ReportComponent, canActivate: [certGuard] },

    { path: 'drug-rag', component: DrugRagComponent, canActivate: [certGuard] },

    { path: 'not-403', component: Not403Component }

];
