package cl.maestros.catalogo.service;

import cl.maestros.catalogo.dto.CategoriaRequest;
import cl.maestros.catalogo.dto.CategoriaResponse;
import cl.maestros.catalogo.exception.ApiException;
import cl.maestros.catalogo.model.Categoria;
import cl.maestros.catalogo.repository.CategoriaRepository;
import cl.maestros.catalogo.repository.ProductoRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// CRUD de categorias. Reglas: el nombre no se repite (409) y una categoria con productos no se borra (409).
@Service
public class CategoriaService {

    private final CategoriaRepository categorias;
    private final ProductoRepository productos;

    public CategoriaService(CategoriaRepository categorias, ProductoRepository productos) {
        this.categorias = categorias;
        this.productos = productos;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categorias.findAllByOrderByIdAsc().stream().map(CategoriaResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse obtener(Short id) {
        return CategoriaResponse.desde(buscar(id));
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest r) {
        String nombre = r.nombre().trim();
        validarNombreLibre(nombre, null);
        Categoria c = new Categoria();
        short ultimo = categorias.findTopByOrderByIdDesc().map(Categoria::getId).orElse((short) 0);
        c.setId((short) (ultimo + 1));
        c.setNombre(nombre);
        return CategoriaResponse.desde(categorias.save(c));
    }

    @Transactional
    public CategoriaResponse actualizar(Short id, CategoriaRequest r) {
        Categoria c = buscar(id);
        String nombre = r.nombre().trim();
        validarNombreLibre(nombre, id);
        c.setNombre(nombre);
        return CategoriaResponse.desde(categorias.save(c));
    }

    @Transactional
    public void eliminar(Short id) {
        Categoria c = buscar(id);
        if (productos.existsByCategoriaId(id)) {
            throw ApiException.conflicto("La categoria tiene productos asociados. Muevelos a otra categoria antes de eliminarla.");
        }
        categorias.delete(c);
    }

    private void validarNombreLibre(String nombre, Short idPropio) {
        categorias.findByNombreIgnoreCase(nombre)
                .filter(existente -> !existente.getId().equals(idPropio))
                .ifPresent(existente -> {
                    throw ApiException.conflicto("Ya existe una categoria llamada " + existente.getNombre() + ".");
                });
    }

    private Categoria buscar(Short id) {
        return categorias.findById(id).orElseThrow(() -> ApiException.noEncontrado("Categoria no encontrada."));
    }
}
