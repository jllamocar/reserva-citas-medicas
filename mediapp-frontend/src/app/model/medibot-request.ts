import { MedibotMessage } from './medibot-message';

// Cuerpo de POST /v1/medibot (MedibotRequestDTO): history va del turno mas antiguo al mas reciente
export class MedibotRequest{
    message: string;
    history?: MedibotMessage[];
}
