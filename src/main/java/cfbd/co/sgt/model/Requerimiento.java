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
@Table(name = "requerimiento")
@Getter
@Setter 
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)

public class Requerimiento {
    @Id
    @Column(name = "id_requerimiento")
    @GeneratedValue (strategy = GenerationType.UUID)
    private UUID id_requerimiento;

    // Relación con la entidad Usuario (muchos requerimientos pertenecen a un usuario)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    // Relación con la entidad Estado (muchos requerimientos pertenecen a un estado)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado", nullable = false)
    private Estado estado;

    // Relación con la entidad Especialidad (muchos requerimientos pertenecen a una especialidad)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_especialidad", nullable = false)
    private Especialidad especialidad;

    // Relación con la entidad Solicitud (opcional): un Requerimiento puede
    // originarse de una Solicitud que resultó estar fuera de contrato (ver
    // SolicitudServiceImpl.generarRequerimientoDesdeSolicitud), o crearse de
    // forma independiente (nullable) como ya lo permitía el flujo existente.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = true)
    private Solicitud solicitud;

    @Column (name = "numero_requerimiento")
    private String numeroRequerimiento;

    @Column (name = "fecha_registro")
    private Instant fecha_registro;

    @Column (name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Column (name = "url_adjunto")
    private String url_adjunto;

    // Cuándo se avisó por correo a los Administradores que venció el SLA de
    // decisión (aprobado 2026-10-19); null = aún no avisado. Evita repetir el
    // aviso tras un reinicio (ver AvisoSlaRequerimientoJob).
    @Column (name = "fecha_aviso_sla")
    private Instant fecha_aviso_sla;

    // Borrado lógico (decisión 2026-11-12): eliminar no borra la fila, la
    // marca. @SQLRestriction la oculta de toda consulta JPA; el historial y la
    // auditoría se conservan.
    @Column (name = "eliminado_en")
    private Instant eliminado_en;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_eliminado", nullable = true)
    private Usuario usuario_eliminado;

    // Relación con la entidad Aprobacion (un requerimiento puede tener muchas aprobaciones)
    @OneToMany(mappedBy = "requerimiento", fetch = FetchType.LAZY)
    private List<Aprobacion> aprobaciones = new ArrayList<>();

    // Relación con la entidad HistorialRequerimiento (un requerimiento puede tener muchos historiales de requerimiento)
    @OneToMany(mappedBy = "requerimiento", fetch = FetchType.LAZY)
    private List<HistorialRequerimiento> historiales = new ArrayList<>();

    // Relación con la entidad Orden (un requerimiento puede tener muchas órdenes)
    @OneToMany(mappedBy = "requerimiento", fetch = FetchType.LAZY)
    private List<Orden> ordenes = new ArrayList<>();

}
