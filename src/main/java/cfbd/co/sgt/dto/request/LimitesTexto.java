package cfbd.co.sgt.dto.request;

/**
 * Longitudes máximas compartidas por los DTO. Los textos libres de negocio
 * (descripción, comentario, motivo, observación) se guardan en columnas TEXT
 * (ver db/init.sql); el límite solo evita cuerpos desproporcionados.
 */
public final class LimitesTexto {

    /** Descripciones y comentarios de Solicitud, RQ, OT, Aprobación, Derivación e historiales (~1.500 palabras). */
    public static final int TEXTO_LARGO = 10_000;

    private LimitesTexto() {
    }
}
