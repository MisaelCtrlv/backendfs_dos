package cl.maestros.catalogo.controller;

import cl.maestros.catalogo.dto.ProductoResponse;
import cl.maestros.catalogo.dto.reporte.CompraClienteResponse;
import cl.maestros.catalogo.dto.reporte.ProductoVendidoResponse;
import cl.maestros.catalogo.dto.reporte.ReporteVentasResponse;
import cl.maestros.catalogo.service.ReporteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Reportes para el personal. Fechas en formato AAAA-MM-DD; sin fechas, los ultimos 30 dias.
@RestController
@RequestMapping("/api/v1/reportes")
@PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR')")
@Tag(name = "Reportes", description = "Solo admin y vendedor. Calculados desde los pedidos guardados")
public class ReporteController {

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping("/ventas")
    @Operation(summary = "Ventas del periodo: total, ticket promedio, cuenta corriente y pedidos por estado. 400 si las fechas no son validas")
    public ReporteVentasResponse ventas(
            @Parameter(example = "2026-12-01") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(example = "2026-12-31") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.ventas(desde, hasta);
    }

    @GetMapping("/mas-vendidos")
    @Operation(summary = "Productos mas vendidos del periodo por unidades (limite 1 a 50, por defecto 10)")
    public List<ProductoVendidoResponse> masVendidos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer limite) {
        return reporteService.masVendidos(desde, hasta, limite);
    }

    @GetMapping("/clientes")
    @Operation(summary = "Compras por cliente en el periodo, de mayor a menor monto")
    public List<CompraClienteResponse> clientes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.comprasPorCliente(desde, hasta);
    }

    @GetMapping("/stock-critico")
    @Operation(summary = "Productos con stock igual o menor que su stock minimo")
    public List<ProductoResponse> stockCritico() {
        return reporteService.stockCritico();
    }
}
