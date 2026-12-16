package cl.maestros.catalogo.controller;

import cl.maestros.catalogo.dto.CoberturaResponse;
import cl.maestros.catalogo.service.CoberturaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cobertura")
@Tag(name = "Cobertura", description = "Zona de despacho a domicilio")
public class CoberturaController {

    private final CoberturaService coberturaService;

    public CoberturaController(CoberturaService coberturaService) {
        this.coberturaService = coberturaService;
    }

    @GetMapping
    @Operation(summary = "Revisar si una direccion de obra (coordenadas) esta dentro de la zona de despacho (publico). 400 si faltan o no son validas")
    public CoberturaResponse revisar(@Parameter(example = "-29.91") @RequestParam(required = false) Double lat,
                                     @Parameter(example = "-71.24") @RequestParam(required = false) Double lng) {
        return coberturaService.revisar(lat, lng);
    }
}
