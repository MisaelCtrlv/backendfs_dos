package cl.maestros.catalogo.repository;

import cl.maestros.catalogo.model.Categoria;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Short> {

    List<Categoria> findAllByOrderByIdAsc();

    Optional<Categoria> findByNombreIgnoreCase(String nombre);

    // La tabla usa SMALLINT sin secuencia: el siguiente id es el mayor + 1
    Optional<Categoria> findTopByOrderByIdDesc();
}
