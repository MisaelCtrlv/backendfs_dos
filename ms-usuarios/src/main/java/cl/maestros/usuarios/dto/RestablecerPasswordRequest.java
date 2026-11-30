package cl.maestros.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// El administrador asigna una contrasena nueva a otra cuenta (por ejemplo, si la olvido)
public record RestablecerPasswordRequest(
        @NotBlank(message = "La contrasena nueva es obligatoria.")
        @Pattern(regexp = Validaciones.CLAVE_FUERTE, message = Validaciones.MENSAJE_CLAVE)
        String passwordNueva) {
}
