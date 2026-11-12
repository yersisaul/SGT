package cfbd.co.sgt.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import cfbd.co.sgt.model.NotaOrden;

@Repository
public interface NotaOrdenRepository extends JpaRepository<NotaOrden, UUID> {

    // JPQL explícito: el id de Orden no se llama "id" (ver OrdenRepository).
    @Query("select n from NotaOrden n join fetch n.usuario where n.orden.id_orden = :idOrden order by n.fecha")
    List<NotaOrden> findByOrden(@Param("idOrden") UUID idOrden);
}
