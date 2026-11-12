package cfbd.co.sgt.model;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.Instant;

@Entity
@SQLRestriction("eliminado_en IS NULL")
@Table(name = "orden")
@Getter
@Setter 
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)

public class Orden {
    @Id
    @Column(name = "id_orden")
    @GeneratedValue (strategy = GenerationType.UUID)
    private UUID id_orden;

    // Ejecutor de la OT. null mientras está en la cola de su especialidad o
    // "Devuelta" (PRD D13/D15): la OT se asigna a una especialidad, no a una persona.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", nullable = true)
    private Usuario usuario;

    // Relación con la entidad Estado (una orden tiene un estado)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estado", nullable = false)
    private Estado estado;

    // Relación con la entidad Especialidad (una orden tiene una especialidad)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_especialidad", nullable = false)
    private Especialidad especialidad;

    // Relación con la entidad Solicitud (una orden pertenece a una solicitud)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = true)
    private Solicitud solicitud;

    // Relación con la entidad Requerimiento (una orden pertenece a un requerimiento)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_requerimiento", nullable = true)
    private Requerimiento requerimiento;

    @Column (name = "numero_orden")
    private String numeroOrden;

    @Column (name = "fecha_registro")
    private Instant fecha_registro;

    @Column (name = "fecha_cierre")
    private Instant fecha_cierre;

    @Column (name = "url_adjunto")
    private String url_adjunto;

    // Borrado lógico (decisión 2026-11-12): eliminar no borra la fila, la
    // marca. @SQLRestriction la oculta de toda consulta JPA; el historial y la
    // auditoría se conservan.
    @Column (name = "eliminado_en")
    private Instant eliminado_en;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_eliminado", nullable = true)
    private Usuario usuario_eliminado;

    // Relación con la entidad HistorialOrden (una orden puede tener muchos historiales de orden)
    @OneToMany(mappedBy = "orden", fetch = FetchType.LAZY)
    private List<HistorialOrden> historiales = new ArrayList<>();
}
