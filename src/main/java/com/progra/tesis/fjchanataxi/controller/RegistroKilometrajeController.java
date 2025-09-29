package com.progra.tesis.fjchanataxi.controller;

import com.progra.tesis.fjchanataxi.dto.RegistroKilometrajeDTO;
import com.progra.tesis.fjchanataxi.service.RegistroKilometrajeService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping(value = "/registros-km", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class RegistroKilometrajeController {

    private final RegistroKilometrajeService registroService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','TECNICO')")
    public ResponseEntity<RegistroKilometrajeDTO> crear(@RequestBody RegistroKilometrajeDTO dto) {
        RegistroKilometrajeDTO creado = registroService.crear(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @GetMapping("/vehiculo/{vehiculoId}")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','TECNICO')")
    public ResponseEntity<List<RegistroKilometrajeDTO>> listarPorVehiculo(@PathVariable Long vehiculoId) {
        return ResponseEntity.ok(registroService.listarPorVehiculo(vehiculoId));
    }

    @GetMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','TECNICO')")
    public ResponseEntity<List<RegistroKilometrajeDTO>> listarPorUsuario(@PathVariable Long usuarioId) {
        return ResponseEntity.ok(registroService.listarPorUsuario(usuarioId));
    }

    @GetMapping("/vehiculo/{vehiculoId}/rango")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','TECNICO')")
    public ResponseEntity<List<RegistroKilometrajeDTO>> listarPorRango(@PathVariable Long vehiculoId,
                                                                       @RequestParam LocalDateTime desde,
                                                                       @RequestParam LocalDateTime hasta) {
        return ResponseEntity.ok(registroService.listarPorRangoFecha(vehiculoId, desde, hasta));
    }

    @GetMapping("/vehiculo/{vehiculoId}/ultimo")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','TECNICO')")
    public ResponseEntity<RegistroKilometrajeDTO> ultimo(@PathVariable @Min(1) Long vehiculoId) {
        return ResponseEntity.ok(registroService.ultimoDeVehiculo(vehiculoId));
    }
}
