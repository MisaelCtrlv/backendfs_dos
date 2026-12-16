package cl.maestros.catalogo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cl.maestros.catalogo.dto.CambioEstadoRequest;
import cl.maestros.catalogo.dto.PedidoItemRequest;
import cl.maestros.catalogo.dto.PedidoRequest;
import cl.maestros.catalogo.dto.PedidoResponse;
import cl.maestros.catalogo.exception.ApiException;
import cl.maestros.catalogo.model.DetallePedido;
import cl.maestros.catalogo.model.Pedido;
import cl.maestros.catalogo.model.Producto;
import cl.maestros.catalogo.repository.PedidoRepository;
import cl.maestros.catalogo.repository.ProductoRepository;
import cl.maestros.catalogo.security.UsuarioAutenticado;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

// Regla principal del caso: un pedido no puede superar el stock. Repositorios y EntityManager simulados.
@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    private static final UsuarioAutenticado CLIENTE = new UsuarioAutenticado(4, "cliente@maestros.cl", "cliente");
    private static final UsuarioAutenticado CONTRATISTA = new UsuarioAutenticado(3, "contratista@maestros.cl", "contratista");
    private static final UsuarioAutenticado VENDEDOR = new UsuarioAutenticado(2, "vendedor@maestros.cl", "vendedor");

    @Mock
    private PedidoRepository pedidos;
    @Mock
    private ProductoRepository productos;
    @Mock
    private EntityManager entityManager;

    private PedidoService servicio;
    private Producto cemento;

    @BeforeEach
    void preparar() {
        servicio = new PedidoService(pedidos, productos, entityManager);
        cemento = new Producto();
        cemento.setCodigo("MC001");
        cemento.setNombre("Cemento 25 kg");
        cemento.setPrecioVenta(6990);
        cemento.setPrecioOferta(5990);
        cemento.setStock(10);
        cemento.setStockMinimo(3);
    }

    private static PedidoRequest retiro(String codigo, int cantidad) {
        return new PedidoRequest(List.of(new PedidoItemRequest(codigo, cantidad)), "retiro", null);
    }

    @Test
    @DisplayName("Crear un pedido descuenta el stock y el servidor calcula total y condicion de pago")
    void crearDescuentaStock() {
        // Arrange
        when(productos.bloquearPorCodigos(anyCollection())).thenReturn(List.of(cemento));
        when(pedidos.siguienteId()).thenReturn(12L);

        // Act
        PedidoResponse pedido = servicio.crear(retiro("mc001", 3), CLIENTE);

        // Assert
        assertEquals("FM-00012", pedido.numero());
        assertEquals(7, cemento.getStock());
        assertEquals(3 * 5990, pedido.total()); // usa el precio de oferta
        assertEquals("Pendiente", pedido.estado());
        assertEquals(PedidoService.PAGO_AL_RETIRAR, pedido.condicionPago());
        assertEquals(4, pedido.idUsuario());
        verify(entityManager).persist(any(Pedido.class));
    }

    @Test
    @DisplayName("Si el pedido supera el stock responde 409 con el detalle, sin guardar ni descontar")
    void crearSinStockSuficiente() {
        // Arrange
        when(productos.bloquearPorCodigos(anyCollection())).thenReturn(List.of(cemento));

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.crear(retiro("MC001", 11), CLIENTE));

        // Assert
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertTrue(error.getDetalles().get(0).contains("pediste 11, hay 10"));
        assertEquals(10, cemento.getStock());
        verify(entityManager, never()).persist(any());
    }

    @Test
    @DisplayName("El contratista queda con pago pendiente a fin de mes")
    void contratistaPagaAFinDeMes() {
        // Arrange
        when(productos.bloquearPorCodigos(anyCollection())).thenReturn(List.of(cemento));
        when(pedidos.siguienteId()).thenReturn(1L);
        var despacho = new PedidoRequest(List.of(new PedidoItemRequest("MC001", 1)), "despacho", "Av. del Mar 100");

        // Act
        PedidoResponse pedido = servicio.crear(despacho, CONTRATISTA);

        // Assert
        assertEquals(PedidoService.PAGO_FIN_DE_MES, pedido.condicionPago());
        assertEquals("Av. del Mar 100", pedido.direccionDespacho());
    }

    @Test
    @DisplayName("Un despacho sin direccion responde 400 antes de tocar el stock")
    void despachoSinDireccion() {
        // Arrange
        var despacho = new PedidoRequest(List.of(new PedidoItemRequest("MC001", 1)), "despacho", "  ");

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.crear(despacho, CLIENTE));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(productos);
    }

    @Test
    @DisplayName("Un producto que no existe responde 400")
    void productoInexistente() {
        // Arrange
        when(productos.bloquearPorCodigos(anyCollection())).thenReturn(List.of());

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.crear(retiro("XX999", 1), CLIENTE));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertEquals(List.of("XX999"), error.getDetalles());
    }

    @Test
    @DisplayName("El estado solo avanza al siguiente: saltarse un paso responde 409")
    void noPermiteSaltarseEstados() {
        // Arrange
        Pedido pedido = pedidoPendiente(4, 2);
        when(pedidos.findByNumero("FM-00001")).thenReturn(Optional.of(pedido));

        // Act
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.cambiarEstado("FM-00001", new CambioEstadoRequest("Entregado"), VENDEDOR));

        // Assert
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("Pendiente", pedido.getEstado());
    }

    @Test
    @DisplayName("Anular un pedido pendiente devuelve el stock al catalogo")
    void anularDevuelveStock() {
        // Arrange
        Pedido pedido = pedidoPendiente(4, 2);
        cemento.setStock(8);
        when(pedidos.findByNumero("FM-00001")).thenReturn(Optional.of(pedido));
        when(productos.bloquearPorCodigos(anyCollection())).thenReturn(List.of(cemento));

        // Act
        PedidoResponse anulado = servicio.anular("FM-00001", CLIENTE);

        // Assert
        assertEquals("Anulado", anulado.estado());
        assertEquals(10, cemento.getStock());
    }

    @Test
    @DisplayName("Un cliente no puede ver el pedido de otra persona (403)")
    void clienteNoVePedidoAjeno() {
        // Arrange: el pedido es del usuario 9
        when(pedidos.findByNumero("FM-00001")).thenReturn(Optional.of(pedidoPendiente(9, 1)));

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.obtener("FM-00001", CLIENTE));

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    @DisplayName("Solo los contratistas tienen saldo de cuenta corriente")
    void saldoSoloContratista() {
        ApiException error = assertThrows(ApiException.class, () -> servicio.saldo(CLIENTE));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(pedidos);
    }

    private Pedido pedidoPendiente(int idUsuario, int cantidad) {
        Pedido pedido = new Pedido();
        pedido.setId(1);
        pedido.setNumero("FM-00001");
        pedido.setEstado("Pendiente");
        pedido.setTipoEntrega("retiro");
        pedido.setIdUsuario(idUsuario);
        pedido.agregarDetalle(new DetallePedido(cemento, cantidad, cemento.precioFinal()));
        pedido.setTotal(cantidad * cemento.precioFinal());
        assertNull(pedido.getDireccionDespacho());
        return pedido;
    }

    @Test
    @DisplayName("El personal consulta el historial de un cliente con ?usuario")
    void personalVeHistorialDeUnCliente() {
        when(pedidos.findByIdUsuarioOrderByFechaDesc(4)).thenReturn(List.of());

        servicio.listar(VENDEDOR, 4);

        verify(pedidos).findByIdUsuarioOrderByFechaDesc(4);
    }

    @Test
    @DisplayName("Un cliente no puede pedir el historial de otro usuario (403)")
    void clienteNoVeHistorialAjeno() {
        ApiException e = assertThrows(ApiException.class, () -> servicio.listar(CLIENTE, 3));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
        verifyNoInteractions(pedidos);
    }

    @Test
    @DisplayName("Sin ?usuario: el personal ve todos y el cliente solo los suyos")
    void listarSinFiltro() {
        when(pedidos.findAllByOrderByFechaDesc()).thenReturn(List.of());
        when(pedidos.findByIdUsuarioOrderByFechaDesc(4)).thenReturn(List.of());

        servicio.listar(VENDEDOR);
        servicio.listar(CLIENTE);

        verify(pedidos).findAllByOrderByFechaDesc();
        verify(pedidos).findByIdUsuarioOrderByFechaDesc(4);
    }
}
