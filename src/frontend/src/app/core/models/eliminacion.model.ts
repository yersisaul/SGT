/** Contrato real de ImpactoEliminacionResponse (GET /{recurso}/{id}/impacto-eliminacion):
 * lo que arrastra el borrado lógico en cascada de una Solicitud o un Requerimiento. */
export interface ImpactoEliminacionResponse {
  requerimientos: string[];
  ordenes: string[];
  ordenesAbiertas: string[];
}
