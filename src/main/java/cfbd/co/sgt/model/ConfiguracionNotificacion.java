package cfbd.co.sgt.model;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Roles que reciben el correo de un hito del proceso (mejora 2026-11-12).
 * Una fila por evento: si existe con la lista vacía, nadie recibe el correo
 * (el seeder no vuelve a poner los roles por defecto).
 */
@Entity
@Table(name = "configuracion_notificacion")
@Getter
@Setter
@NoArgsConstructor
public class ConfiguracionNotificacion {

    @Id
    @Column(name = "id_configuracion_notificacion")
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id_configuracion_notificacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "evento", nullable = false, unique = true, length = 40)
    private EventoNotificacion evento;

    // Unidireccional: Rol no necesita conocer sus notificaciones.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "configuracion_notificacion_rol",
            joinColumns = @JoinColumn(name = "id_configuracion_notificacion"),
            inverseJoinColumns = @JoinColumn(name = "id_rol"))
    private Set<Rol> roles = new HashSet<>();

    @Column(name = "fecha_modificacion")
    private Instant fecha_modificacion;

    // Último usuario que cambió los destinatarios (null mientras conserve los del seeder).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_modificacion")
    private Usuario usuario_modificacion;
}
