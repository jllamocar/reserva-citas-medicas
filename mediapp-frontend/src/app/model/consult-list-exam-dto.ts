import { Consult } from './consult';
import { Exam } from './exam';

// Body del POST transaccional: la consulta con sus detalles + los examenes solicitados
export class ConsultListExamDTO{
    consult: Consult;
    lstExam: Exam[];
}
