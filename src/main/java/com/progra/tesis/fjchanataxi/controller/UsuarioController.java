package com.progra.tesis.fjchanataxi.controller;

import com.progra.tesis.fjchanataxi.dto.UsuarioDTO;
import com.progra.tesis.fjchanataxi.dto.UsuarioRespuestaDTO;
import com.progra.tesis.fjchanataxi.enums.EstadoUsuario;
import com.progra.tesis.fjchanataxi.enums.Rol;
import com.progra.tesis.fjchanataxi.service.UsuarioService;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para gestionar usuarios.
 * Nota: El manejo de errores está centralizado en GlobalExceptionHandler.
 */
@RestController
@RequestMapping(value = "/usuarios", produces = MediaType.APPLICATION_JSON_VALUE)
@CrossOrigin
@Validated
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    /** GET /usuarios
     *  Lista todos los usuarios.
     */
    @GetMapping
    public ResponseEntity<List<UsuarioRespuestaDTO>> listar() {
        return ResponseEntity.ok(usuarioService.listar());
    }

    /** GET /usuarios/{id}
     *  Recupera un usuario por su ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioRespuestaDTO> obtener(@PathVariable @Min(1) Long id) {
        return ResponseEntity.ok(usuarioService.obtener(id));
    }

    /** GET /usuarios/cedula/{cedula}
     *  Busca un usuario por cédula (coincidencia exacta).
     */
    @GetMapping("/cedula/{cedula}")
    public ResponseEntity<UsuarioRespuestaDTO> buscarPorCedula(@PathVariable String cedula) {
        return ResponseEntity.ok(usuarioService.buscarPorCedula(cedula));
    }

    /** GET /usuarios/email/{email}
     *  Busca un usuario por email (coincidencia exacta, case-insensitive).
     */
    @GetMapping("/email/{email}")
    public ResponseEntity<UsuarioRespuestaDTO> buscarPorEmail(@PathVariable String email) {
        return ResponseEntity.ok(usuarioService.buscarPorEmail(email));
    }

    /** GET /usuarios/buscar
     *  Busca usuarios por nombre y/o apellido (like).
     *  Ejemplos:
     *   - /usuarios/buscar?nombre=Juan
     *   - /usuarios/buscar?apellido=Perez
     *   - /usuarios/buscar?nombre=Juan&apellido=Perez
     */
    @GetMapping("/buscar")
    public ResponseEntity<List<UsuarioRespuestaDTO>> buscarPorNombreApellido(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String apellido) {
        return ResponseEntity.ok(usuarioService.buscarPorNombreYApellido(nombre, apellido));
    }

    /** GET /usuarios/nombre/{nombre}
     *  Busca usuarios por nombre (like).
     */
    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<List<UsuarioRespuestaDTO>> buscarPorNombre(@PathVariable String nombre) {
        return ResponseEntity.ok(usuarioService.buscarPorNombre(nombre));
    }

    /** GET /usuarios/apellido/{apellido}
     *  Busca usuarios por apellido (like).
     */
    @GetMapping("/apellido/{apellido}")
    public ResponseEntity<List<UsuarioRespuestaDTO>> buscarPorApellido(@PathVariable String apellido) {
        return ResponseEntity.ok(usuarioService.buscarPorApellido(apellido));
    }

    /** GET /usuarios/rol/{rol}
     *  Lista usuarios por rol (enum). Ej: ADMIN, MECANICO, SUPERVISOR.
     */
    @GetMapping("/rol/{rol}")
    public ResponseEntity<List<UsuarioRespuestaDTO>> buscarPorRol(@PathVariable Rol rol) {
        return ResponseEntity.ok(usuarioService.buscarPorRol(rol));
    }

    /** GET /usuarios/estado/{estado}
     *  Lista usuarios por estado (enum). Ej: ACTIVO, INACTIVO, BLOQUEADO.
     */
    @GetMapping("/estado/{estado}")
    public ResponseEntity<List<UsuarioRespuestaDTO>> buscarPorEstado(@PathVariable EstadoUsuario estado) {
        return ResponseEntity.ok(usuarioService.buscarPorEstado(estado));
    }

    /** GET /usuarios/search
     *  Búsqueda de texto libre en nombre, apellido, email y cédula.
     *  Ej: /usuarios/search?q=juan
     */
    @GetMapping("/search")
    public ResponseEntity<List<UsuarioRespuestaDTO>> search(@RequestParam String q) {
        return ResponseEntity.ok(usuarioService.buscarTextoLibre(q));
    }

    /** POST /usuarios
     *  Crea un nuevo usuario.
     *  Reglas de negocio: valida unicidad de email y cédula en el service.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UsuarioRespuestaDTO> crear(@RequestBody UsuarioDTO dto) {
        UsuarioRespuestaDTO created = usuarioService.crear(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** PUT /usuarios/{id}
     *  Actualiza parcialmente un usuario existente (solo campos enviados).
     *  Reglas de negocio: valida colisiones de email/cédula en el service.
     */
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UsuarioRespuestaDTO> actualizar(@PathVariable @Min(1) Long id,
                                                          @RequestBody UsuarioDTO dto) {
        return ResponseEntity.ok(usuarioService.actualizar(id, dto));
    }

    /** DELETE /usuarios/{id}
     *  Elimina un usuario por su ID.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable @Min(1) Long id) {
        usuarioService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
