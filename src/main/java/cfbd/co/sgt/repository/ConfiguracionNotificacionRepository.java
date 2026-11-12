package cfbd.co.sgt.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cfbd.co.sgt.model.ConfiguracionNotificacion;
import cfbd.co.sgt.model.EventoNotificacion;

public interface ConfiguracionNotificacionRepository extends JpaRepository<ConfiguracionNotificacion, UUID> {

    Optional<ConfiguracionNotificacion> findByEvento(EventoNotificacion evento);

    // JPQL explícito: el id de Rol se llama id_rol (ver UsuarioRepository).
    @Query("select c from ConfiguracionNotificacion c join c.roles r where r.id_rol = :idRol")
    List<ConfiguracionNotificacion> findByRol(@Param("idRol") UUID idRol);
}
