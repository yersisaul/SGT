package cfbd.co.sgt.dto.response;

import java.util.List;

/**
 * Lo que arrastra eliminar una Solicitud o un Requerimiento (borrado lógico
 * en cascada, decisión 2026-11-12). El frontend lo muestra en la
 * confirmación antes de eliminar.
 */
public record ImpactoEliminacionResponse(
        List<String> requerimientos,
        List<String> ordenes,
        List<String> ordenesAbiertas) {
}
