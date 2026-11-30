package cl.maestros.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// Cambio de contrasena de la propia cuenta: exige la contrasena actual
public record CambioPasswordRequest(
        @NotBlank(message = "La contrasena actual es obligatoria.")
        String passwordActual,

        @NotBlank(message = "La contrasena nueva es obligatoria.")
        @Pattern(regexp = Validaciones.CLAVE_FUERTE, message = Validaciones.MENSAJE_CLAVE)
        String passwordNueva) {
}
