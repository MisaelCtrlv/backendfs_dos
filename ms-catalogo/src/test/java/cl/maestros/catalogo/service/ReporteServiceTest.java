package cl.maestros.catalogo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import cl.maestros.catalogo.dto.reporte.CompraClienteResponse;
import cl.maestros.catalogo.dto.reporte.ProductoVendidoResponse;
import cl.maestros.catalogo.dto.reporte.ReporteVentasResponse;
import cl.maestros.catalogo.exception.ApiException;
import cl.maestros.catalogo.model.Categoria;
import cl.maestros.catalogo.model.DetallePedido;
import cl.maestros.catalogo.model.Pedido;
import cl.maestros.catalogo.model.Producto;
import cl.maestros.catalogo.repository.PedidoRepository;
import cl.maestros.catalogo.repository.ProductoRepository;
import cl.maestros.catalogo.repository.UsuarioLecturaRepository;
import cl.maestros.catalogo.repository.UsuarioLecturaRepository.UsuarioResumen;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

// Reportes calculados desde pedidos simulados: los anulados no suman ventas
@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock
    private PedidoRepository pedidos;
    @Mock
    private ProductoRepository productos;
    @Mock
    private UsuarioLecturaRepository usuarios;

    private ReporteService servicio;
    private Producto cemento;
    private Producto taladro;

    private static final LocalDate DESDE = LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 12, 15);

    @BeforeEach
    void preparar() {
        servicio = new ReporteService(pedidos, productos, usuarios);
        Categoria categoria = new Categoria();
        categoria.setId((short) 1);
        categoria.setNombre("Mat. Construcción");
        cemento = producto("MC001", "Cemento 25 kg", categoria);
        taladro = producto("HE001", "Taladro percutor", categoria);
    }

    private static Producto producto(String codigo, String nombre, Categoria categoria) {
        Producto p = new Producto();
        p.setCodigo(codigo);
        p.setNombre(nombre);
        p.setCategoria(categoria);
        return p;
    }

    private static Pedido pedido(int usuario, String estado, String condicion, int dia, Object... lineas) {
        Pedido p = new Pedido();
        p.setIdUsuario(usuario);
        p.setEstado(estado);
        p.setCondicionPago(condicion);
        p.setFecha(OffsetDateTime.parse(String.format("2026-12-%02dT12:00:00-03:00", dia)));
        int total = 0;
        for (int i = 0; i < lineas.length; i += 3) {
            DetallePedido d = new DetallePedido((Producto) lineas[i], (Integer) lineas[i + 1], (Integer) lineas[i + 2]);
            p.getDetalles().add(d);
            total += (Integer) lineas[i + 1] * (Integer) lineas[i + 2];
        }
        p.setTotal(total);
        return p;
    }

    private void conPedidos(Pedido... lista) {
        when(pedidos.findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(any(), any())).thenReturn(List.of(lista));
    }

    @Test
    @DisplayName("Ventas: suma solo pedidos vigentes y cuenta todos los estados")
    void ventas() {
        conPedidos(
                pedido(4, "Entregado", PedidoService.PAGO_AL_RETIRAR, 2, cemento, 2, 5000),
                pedido(3, "Pendiente", PedidoService.PAGO_FIN_DE_MES, 3, taladro, 1, 40000),
                pedido(4, "Anulado", PedidoService.PAGO_AL_RETIRAR, 4, cemento, 10, 5000));

        ReporteVentasResponse r = servicio.ventas(DESDE, HASTA);

        assertEquals(3, r.cantidadPedidos());
        assertEquals(2, r.pedidosVigentes());
        assertEquals(50000, r.totalVendido());
        assertEquals(25000, r.ticketPromedio());
        assertEquals(40000, r.totalCuentaCorriente());
        assertEquals(5, r.porEstado().size());
        assertEquals(1, r.porEstado().stream().filter(e -> e.estado().equals("Anulado")).findFirst().orElseThrow().cantidad());
    }

    @Test
    @DisplayName("Ventas sin pedidos: todo en cero, sin dividir por cero")
    void ventasVacio() {
        conPedidos();

        ReporteVentasResponse r = servicio.ventas(DESDE, HASTA);

        assertEquals(0, r.totalVendido());
        assertEquals(0, r.ticketPromedio());
    }

    @Test
    @DisplayName("Mas vendidos: ordena por unidades y no cuenta anulados")
    void masVendidos() {
        conPedidos(
                pedido(4, "Entregado", PedidoService.PAGO_AL_RETIRAR, 2, cemento, 2, 5000, taladro, 1, 40000),
                pedido(3, "Pendiente", PedidoService.PAGO_FIN_DE_MES, 3, cemento, 3, 5000),
                pedido(4, "Anulado", PedidoService.PAGO_AL_RETIRAR, 4, taladro, 10, 40000));

        List<ProductoVendidoResponse> r = servicio.masVendidos(DESDE, HASTA, 5);

        assertEquals(2, r.size());
        assertEquals("MC001", r.get(0).codigo());
        assertEquals(5, r.get(0).unidades());
        assertEquals(25000, r.get(0).total());
        assertEquals(1, r.get(1).unidades());
    }

    @Test
    @DisplayName("Mas vendidos: limite fuera de rango responde 400")
    void limiteInvalido() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> servicio.masVendidos(DESDE, HASTA, 0)).getStatus());
    }

    @Test
    @DisplayName("Compras por cliente: agrupa, agrega nombre y ordena por monto")
    void comprasPorCliente() {
        conPedidos(
                pedido(4, "Entregado", PedidoService.PAGO_AL_RETIRAR, 2, cemento, 2, 5000),
                pedido(3, "Pendiente", PedidoService.PAGO_FIN_DE_MES, 3, taladro, 1, 40000),
                pedido(3, "Entregado", PedidoService.PAGO_FIN_DE_MES, 5, cemento, 1, 5000));
        when(usuarios.buscarPorIds(any())).thenReturn(Map.of(
                3, new UsuarioResumen(3, "Carlos Maturana", "contratista@maestros.cl")));

        List<CompraClienteResponse> r = servicio.comprasPorCliente(DESDE, HASTA);

        assertEquals(2, r.size());
        assertEquals("Carlos Maturana", r.get(0).nombre());
        assertEquals(2, r.get(0).cantidadPedidos());
        assertEquals(45000, r.get(0).totalComprado());
        assertEquals(OffsetDateTime.parse("2026-12-05T12:00:00-03:00"), r.get(0).ultimaCompra());
        assertEquals("Usuario 4", r.get(1).nombre());
    }

    @Test
    @DisplayName("Periodo: desde posterior a hasta responde 400")
    void periodoInvertido() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> servicio.ventas(HASTA, DESDE)).getStatus());
    }

    @Test
    @DisplayName("Periodo: sin fechas usa los ultimos 30 dias; mas de un año responde 400")
    void periodoPorDefecto() {
        ReporteService.Periodo p = ReporteService.periodo(null, HASTA);
        assertEquals(HASTA.minusDays(29), p.desde());
        assertThrows(ApiException.class, () -> ReporteService.periodo(LocalDate.of(2024, 1, 1), HASTA));
    }
}
