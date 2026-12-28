import { ConsultDetail } from './consult-detail';
import { Medic } from './medic';
import { Patient } from './patient';

// Refleja ConsultDTO: user es un objeto con idUser, no un idUser suelto
export class Consult{
    idConsult?: number;
    patient: Patient;
    medic: Medic;
    user: { idUser: number };
    numConsult: string;
    consultDate: string;
    details: ConsultDetail[];
}
