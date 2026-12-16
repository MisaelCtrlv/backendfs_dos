package cl.maestros.catalogo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.maestros.catalogo.dto.CategoriaRequest;
import cl.maestros.catalogo.dto.CategoriaResponse;
import cl.maestros.catalogo.exception.ApiException;
import cl.maestros.catalogo.model.Categoria;
import cl.maestros.catalogo.repository.CategoriaRepository;
import cl.maestros.catalogo.repository.ProductoRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock
    private CategoriaRepository categorias;
    @Mock
    private ProductoRepository productos;

    private CategoriaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CategoriaService(categorias, productos);
    }

    private static Categoria categoria(int id, String nombre) {
        Categoria c = new Categoria();
        c.setId((short) id);
        c.setNombre(nombre);
        return c;
    }

    @Test
    @DisplayName("Lista las categorias ordenadas por id")
    void listar() {
        when(categorias.findAllByOrderByIdAsc()).thenReturn(List.of(categoria(1, "Mat. Construcción"), categoria(2, "Pinturas")));

        List<CategoriaResponse> lista = servicio.listar();

        assertEquals(2, lista.size());
        assertEquals("Pinturas", lista.get(1).nombre());
    }

    @Test
    @DisplayName("Crea una categoria con el siguiente id disponible")
    void crearAsignaId() {
        when(categorias.findByNombreIgnoreCase("Jardinería")).thenReturn(Optional.empty());
        when(categorias.findTopByOrderByIdDesc()).thenReturn(Optional.of(categoria(10, "Seguridad y EPP")));
        when(categorias.save(any(Categoria.class))).thenAnswer(i -> i.getArgument(0));

        CategoriaResponse creada = servicio.crear(new CategoriaRequest("  Jardinería "));

        assertEquals((short) 11, creada.id());
        assertEquals("Jardinería", creada.nombre());
    }

    @Test
    @DisplayName("Rechaza un nombre repetido con 409, sin importar mayusculas")
    void crearNombreRepetido() {
        when(categorias.findByNombreIgnoreCase("pinturas")).thenReturn(Optional.of(categoria(2, "Pinturas")));

        ApiException e = assertThrows(ApiException.class, () -> servicio.crear(new CategoriaRequest("pinturas")));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        verify(categorias, never()).save(any());
    }

    @Test
    @DisplayName("Renombrar con su mismo nombre no es conflicto")
    void actualizarMismoNombre() {
        Categoria pinturas = categoria(2, "Pinturas");
        when(categorias.findById((short) 2)).thenReturn(Optional.of(pinturas));
        when(categorias.findByNombreIgnoreCase("PINTURAS")).thenReturn(Optional.of(pinturas));
        when(categorias.save(pinturas)).thenReturn(pinturas);

        CategoriaResponse r = servicio.actualizar((short) 2, new CategoriaRequest("PINTURAS"));

        assertEquals("PINTURAS", r.nombre());
    }

    @Test
    @DisplayName("Renombrar con el nombre de otra categoria responde 409")
    void actualizarNombreDeOtra() {
        when(categorias.findById((short) 2)).thenReturn(Optional.of(categoria(2, "Pinturas")));
        when(categorias.findByNombreIgnoreCase("Electricidad")).thenReturn(Optional.of(categoria(5, "Electricidad")));

        ApiException e = assertThrows(ApiException.class,
                () -> servicio.actualizar((short) 2, new CategoriaRequest("Electricidad")));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    @DisplayName("Una categoria inexistente responde 404")
    void noEncontrada() {
        when(categorias.findById((short) 99)).thenReturn(Optional.empty());

        ApiException e = assertThrows(ApiException.class, () -> servicio.obtener((short) 99));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    @DisplayName("No elimina una categoria con productos (409)")
    void eliminarConProductos() {
        Categoria c = categoria(1, "Mat. Construcción");
        when(categorias.findById((short) 1)).thenReturn(Optional.of(c));
        when(productos.existsByCategoriaId((short) 1)).thenReturn(true);

        ApiException e = assertThrows(ApiException.class, () -> servicio.eliminar((short) 1));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        verify(categorias, never()).delete(any());
    }

    @Test
    @DisplayName("Elimina una categoria vacia")
    void eliminarVacia() {
        Categoria c = categoria(11, "Jardinería");
        when(categorias.findById((short) 11)).thenReturn(Optional.of(c));
        when(productos.existsByCategoriaId((short) 11)).thenReturn(false);

        servicio.eliminar((short) 11);

        verify(categorias).delete(c);
    }
}
