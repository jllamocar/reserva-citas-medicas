// Parametros de GET /v1/consults/search: las fechas van como yyyy-MM-dd y un filtro ausente no restringe
export class ConsultSearchCriteria{
    from?: string;
    to?: string;
    dni?: string;
    fullName?: string;
}
