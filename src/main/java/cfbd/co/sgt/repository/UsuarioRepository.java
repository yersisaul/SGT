package cfbd.co.sgt.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import cfbd.co.sgt.model.Usuario;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    // Buscar usuario por correo electrónico
    Optional<Usuario> findByEmail(String email);

    // Derivados como existsBy... fallan en esta versión de Spring Data JPA
    // porque el id de Usuario no se llama "id" (ver id_usuario); se usa
    // JPQL explícito para evitar el bug de proyección del exists derivado.
    @Query("select case when count(u) > 0 then true else false end from Usuario u where u.email = :email")
    boolean existsByEmail(@Param("email") String email);

    @Query("select case when count(u) > 0 then true else false end from Usuario u where u.nombres = :nombres and u.eliminado_en is null")
    boolean existsByNombres(@Param("nombres") String nombres);

    // El seeder no recrea a un usuario sembrado que un administrador eliminó.
    @Query("select case when count(u) > 0 then true else false end from Usuario u where u.nombres = :nombres")
    boolean existsByNombresIncluyendoEliminados(@Param("nombres") String nombres);

    // Usuarios no eliminados (borrado lógico, decisión 2026-11-12).
    @Query("select u from Usuario u where u.eliminado_en is null")
    List<Usuario> findActivos();

    @Query("select u from Usuario u where u.id_usuario = :id and u.eliminado_en is null")
    Optional<Usuario> findActivoById(@Param("id") UUID id);

    @Query("select case when count(u) > 0 then true else false end from Usuario u where u.apellidos = :apellidos")
    boolean existsByApellidos(@Param("apellidos") String apellidos);

    // Habilitados o pendientes de habilitación (registros desde el sitio web).
    @Query("select u from Usuario u where u.habilitado = :habilitado and u.eliminado_en is null order by u.nombres, u.apellidos")
    List<Usuario> findByHabilitadoOrderByNombresAscApellidosAsc(@Param("habilitado") boolean habilitado);

    // Usuarios de un rol dado (p. ej. "Operaciones" para el selector de
    // ejecutor). JPQL explícito por el mismo motivo que existsBy... arriba.
    @Query("select distinct u from Usuario u join u.rol.rolPermisos rp where rp.permiso.codigo = :codigoPermiso "
            + "and u.eliminado_en is null order by u.nombres, u.apellidos")
    List<Usuario> findByPermiso(@Param("codigoPermiso") String codigoPermiso);

    // Destinatarios de los correos por rol (configuracion_notificacion).
    @Query("select u from Usuario u where u.habilitado = true and u.eliminado_en is null and u.rol.id_rol in :idsRol")
    List<Usuario> findHabilitadosPorRoles(@Param("idsRol") Collection<UUID> idsRol);
}
