// Catalogo del frontend tomado del diseno: el backend no tiene entidad de consultorio
export class ConsultRoom{
    label: string;
    numConsult: string;
    floor: number;
    specialty: string;
    equipment: string[];
}

// Consult.numConsult es varchar(3): C-101 no cabe, asi que solo se guardan los 3 digitos.
// label, piso, especialidad y equipamiento son solo para mostrar
export const CONSULT_ROOMS: ConsultRoom[] = [
    { label: 'C-101', numConsult: '101', floor: 1, specialty: 'Medicina general', equipment: ['Camilla', 'Tensiómetro', 'Oxímetro'] },
    { label: 'C-102', numConsult: '102', floor: 1, specialty: 'Pediatría', equipment: ['Camilla pediátrica', 'Balanza', 'Otoscopio'] },
    { label: 'C-103', numConsult: '103', floor: 1, specialty: 'Traumatología', equipment: ['Negatoscopio', 'Camilla', 'Goniómetro'] },
    { label: 'C-201', numConsult: '201', floor: 2, specialty: 'Cardiología', equipment: ['Electrocardiógrafo', 'Desfibrilador', 'Tensiómetro'] },
    { label: 'C-202', numConsult: '202', floor: 2, specialty: 'Dermatología', equipment: ['Dermatoscopio', 'Lámpara de luz fría'] },
    { label: 'C-203', numConsult: '203', floor: 2, specialty: 'Ginecología', equipment: ['Camilla ginecológica', 'Ecógrafo'] }
];
