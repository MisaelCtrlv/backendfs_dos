package cl.maestros.catalogo.service;

import cl.maestros.catalogo.dto.ProductoResponse;
import cl.maestros.catalogo.dto.reporte.CompraClienteResponse;
import cl.maestros.catalogo.dto.reporte.ProductoVendidoResponse;
import cl.maestros.catalogo.dto.reporte.ReporteVentasResponse;
import cl.maestros.catalogo.dto.reporte.ReporteVentasResponse.VentaPorEstado;
import cl.maestros.catalogo.exception.ApiException;
import cl.maestros.catalogo.model.DetallePedido;
import cl.maestros.catalogo.model.EstadoPedido;
import cl.maestros.catalogo.model.Pedido;
import cl.maestros.catalogo.repository.PedidoRepository;
import cl.maestros.catalogo.repository.ProductoRepository;
import cl.maestros.catalogo.repository.UsuarioLecturaRepository;
import cl.maestros.catalogo.repository.UsuarioLecturaRepository.UsuarioResumen;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Reportes del negocio calculados desde los pedidos guardados en la base (nada se guarda aparte).
// Los pedidos anulados se informan en "porEstado", pero no suman ventas, unidades ni compras.
@Service
public class ReporteService {

    // Los dias del periodo se cuentan en hora de Chile
    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    static final int DIAS_POR_DEFECTO = 30;
    static final int MAXIMO_DIAS = 366;

    private final PedidoRepository pedidos;
    private final ProductoRepository productos;
    private final UsuarioLecturaRepository usuarios;

    public ReporteService(PedidoRepository pedidos, ProductoRepository productos, UsuarioLecturaRepository usuarios) {
        this.pedidos = pedidos;
        this.productos = productos;
        this.usuarios = usuarios;
    }

    // Periodo validado: sin fechas, los ultimos 30 dias (incluido hoy)
    record Periodo(LocalDate desde, LocalDate hasta) {
    }

    static Periodo periodo(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now(ZONA);
        LocalDate inicio = desde != null ? desde : fin.minusDays(DIAS_POR_DEFECTO - 1);
        if (inicio.isAfter(fin)) {
            throw ApiException.invalido("La fecha desde no puede ser posterior a la fecha hasta.");
        }
        if (inicio.plusDays(MAXIMO_DIAS).isBefore(fin)) {
            throw ApiException.invalido("El periodo puede tener como maximo " + MAXIMO_DIAS + " dias.");
        }
        return new Periodo(inicio, fin);
    }

    private List<Pedido> pedidosDel(Periodo p) {
        return pedidos.findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
                p.desde().atStartOfDay(ZONA).toOffsetDateTime(),
                p.hasta().plusDays(1).atStartOfDay(ZONA).toOffsetDateTime());
    }

    private static boolean vigente(Pedido p) {
        return !EstadoPedido.ANULADO.getTexto().equals(p.getEstado());
    }

    @Transactional(readOnly = true)
    public ReporteVentasResponse ventas(LocalDate desde, LocalDate hasta) {
        Periodo periodo = periodo(desde, hasta);
        List<Pedido> lista = pedidosDel(periodo);
        List<Pedido> vigentes = lista.stream().filter(ReporteService::vigente).toList();

        long total = vigentes.stream().mapToLong(Pedido::getTotal).sum();
        long cuentaCorriente = vigentes.stream()
                .filter(p -> PedidoService.PAGO_FIN_DE_MES.equals(p.getCondicionPago()))
                .mapToLong(Pedido::getTotal).sum();

        // Todos los estados, en el orden del flujo, aunque tengan 0 pedidos
        Map<String, List<Pedido>> agrupados = lista.stream().collect(Collectors.groupingBy(Pedido::getEstado));
        List<VentaPorEstado> porEstado = Arrays.stream(EstadoPedido.values())
                .map(e -> {
                    List<Pedido> delEstado = agrupados.getOrDefault(e.getTexto(), List.of());
                    return new VentaPorEstado(e.getTexto(), delEstado.size(),
                            delEstado.stream().mapToLong(Pedido::getTotal).sum());
                })
                .toList();

        long promedio = vigentes.isEmpty() ? 0 : Math.round((double) total / vigentes.size());
        return new ReporteVentasResponse(periodo.desde(), periodo.hasta(), lista.size(), vigentes.size(),
                total, promedio, cuentaCorriente, porEstado);
    }

    @Transactional(readOnly = true)
    public List<ProductoVendidoResponse> masVendidos(LocalDate desde, LocalDate hasta, Integer limite) {
        int max = limite == null ? 10 : limite;
        if (max < 1 || max > 50) {
            throw ApiException.invalido("El limite debe estar entre 1 y 50.");
        }
        Map<String, long[]> acumulado = new LinkedHashMap<>(); // codigo -> [unidades, total]
        Map<String, DetallePedido> ejemplo = new LinkedHashMap<>();
        for (Pedido p : pedidosDel(periodo(desde, hasta))) {
            if (!vigente(p)) {
                continue;
            }
            for (DetallePedido d : p.getDetalles()) {
                String codigo = d.getProducto().getCodigo();
                long[] valores = acumulado.computeIfAbsent(codigo, c -> new long[2]);
                valores[0] += d.getCantidad();
                valores[1] += (long) d.getCantidad() * d.getPrecioUnitario();
                ejemplo.putIfAbsent(codigo, d);
            }
        }
        return acumulado.entrySet().stream()
                .map(e -> {
                    var producto = ejemplo.get(e.getKey()).getProducto();
                    return new ProductoVendidoResponse(e.getKey(), producto.getNombre(),
                            producto.getCategoria() != null ? producto.getCategoria().getNombre() : null,
                            e.getValue()[0], e.getValue()[1]);
                })
                .sorted(Comparator.comparingLong(ProductoVendidoResponse::unidades).reversed()
                        .thenComparing(ProductoVendidoResponse::codigo))
                .limit(max)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompraClienteResponse> comprasPorCliente(LocalDate desde, LocalDate hasta) {
        Map<Integer, List<Pedido>> porUsuario = pedidosDel(periodo(desde, hasta)).stream()
                .filter(ReporteService::vigente)
                .collect(Collectors.groupingBy(Pedido::getIdUsuario));
        Map<Integer, UsuarioResumen> datos = usuarios.buscarPorIds(porUsuario.keySet());

        List<CompraClienteResponse> resultado = new ArrayList<>();
        porUsuario.forEach((id, lista) -> {
            UsuarioResumen u = datos.get(id);
            resultado.add(new CompraClienteResponse(id,
                    u != null ? u.nombre() : "Usuario " + id,
                    u != null ? u.correo() : null,
                    lista.size(),
                    lista.stream().mapToLong(Pedido::getTotal).sum(),
                    lista.stream().map(Pedido::getFecha).max(Comparator.naturalOrder()).orElse(null)));
        });
        resultado.sort(Comparator.comparingLong(CompraClienteResponse::totalComprado).reversed()
                .thenComparing(CompraClienteResponse::idUsuario));
        return resultado;
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> stockCritico() {
        return productos.buscarStockCritico().stream().map(ProductoResponse::desde).toList();
    }
}
