package cfbd.co.sgt.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import cfbd.co.sgt.model.Derivacion;
import java.util.List;
import java.util.UUID;

@Repository 
public interface DerivacionRepository extends JpaRepository<Derivacion, UUID>  {



    // Excluye las de una Solicitud eliminada (borrado lógico, decisión 2026-11-12).
    @Query("select x from Derivacion x join x.solicitud p where p.eliminado_en is null")
    List<Derivacion> findVigentes();
}
