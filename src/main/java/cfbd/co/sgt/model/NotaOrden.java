package cfbd.co.sgt.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bitácora de atención de una OT (observación 2026-11-12): notas de texto
 * libre que el ejecutor registra mientras atiende, cada una con autor y hora.
 * Complementa el informe técnico (Orden.url_adjunto); no cambia el estado.
 */
@Entity
@Table(name = "nota_orden", indexes = @Index(name = "idx_nota_orden_orden", columnList = "id_orden, fecha"))
@Getter
@Setter
@NoArgsConstructor
public class NotaOrden {

    @Id
    @Column(name = "id_nota_orden")
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id_nota_orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden", nullable = false)
    private Orden orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "texto", columnDefinition = "TEXT", nullable = false)
    private String texto;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;
}
