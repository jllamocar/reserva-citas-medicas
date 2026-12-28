// Turno de la conversacion que se reenvia al backend (MedibotMessageDTO)
export class MedibotMessage{
    role: 'user' | 'assistant';
    content: string;
}
