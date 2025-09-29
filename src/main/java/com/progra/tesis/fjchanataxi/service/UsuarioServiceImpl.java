package com.progra.tesis.fjchanataxi.service;

import com.progra.tesis.fjchanataxi.dto.UsuarioDTO;

import com.progra.tesis.fjchanataxi.model.Usuario;
import com.progra.tesis.fjchanataxi.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/** Lógica de negocio para Usuarios. */
@Service @RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;

    /** Crea un usuario validando unicidad de email y cédula. */
    @Override
    public UsuarioDTO crear(UsuarioDTO dto) {
        if (dto.getEmail() != null && usuarioRepository.existsByEmail(dto.getEmail()))
            throw new ReglaNegocioException("Ya existe un usuario con ese email");
        if (dto.getCedula() != null && usuarioRepository.existsByCedula(dto.getCedula()))
            throw new ReglaNegocioException("Ya existe un usuario con esa cédula");

        Usuario entidad = dtoToEntity(dto, new Usuario());
        return entityToDTO(usuarioRepository.save(entidad));
    }

    /** Actualiza parcialmente un usuario. Controla colisiones de email/cédula. */
    @Override
    public UsuarioDTO actualizar(Long id, UsuarioDTO dto) {
        Usuario e = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        if (dto.getEmail() != null && !dto.getEmail().equals(e.getEmail())
                && usuarioRepository.existsByEmail(dto.getEmail()))
            throw new ReglaNegocioException("Email ya está en uso");

        if (dto.getCedula() != null && (e.getCedula() == null || !dto.getCedula().equals(e.getCedula()))
                && usuarioRepository.existsByCedula(dto.getCedula()))
            throw new ReglaNegocioException("Cédula ya está en uso");

        e = dtoToEntity(dto, e);
        return entityToDTO(usuarioRepository.save(e));
    }

    /** Elimina un usuario por id (si no existe, 404). */
    @Override
    public void eliminar(Long id) {
        Usuario e = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        usuarioRepository.delete(e);
    }

    /** Obtiene detalle por id. */
    @Override
    public UsuarioDTO obtener(Long id) {
        return usuarioRepository.findById(id).map(this::entityToDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    /** Lista todos los usuarios. */
    @Override
    public List<UsuarioDTO> listar() {
        return usuarioRepository.findAll().stream().map(this::entityToDTO).toList();
    }

    /** Busca por cédula (exacta). */
    @Override
    public UsuarioDTO buscarPorCedula(String cedula) {
        String c = limpiar(cedula);
        if (c.isBlank()) throw new ReglaNegocioException("La cédula es obligatoria");
        return usuarioRepository.findByCedula(c).map(this::entityToDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe usuario con esa cédula"));
    }

    /** Busca por email (exacto, case-insensitive). */
    @Override
    public UsuarioDTO buscarPorEmail(String email) {
        String e = limpiar(email).toLowerCase();
        if (e.isBlank()) throw new ReglaNegocioException("El email es obligatorio");
        return usuarioRepository.findByEmailIgnoreCase(e).map(this::entityToDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe usuario con ese email"));
    }

    /** Busca por nombre (like, sin acentos). */
    @Override
    public List<UsuarioDTO> buscarPorNombre(String nombre) {
        String n = normalizarLike(nombre); validarMinimo(n, 2, "El nombre debe tener al menos 2 caracteres");
        return usuarioRepository.findByNombreContainingIgnoreCase(n).stream().map(this::entityToDTO).toList();
    }

    /** Busca por apellido (like). */
    @Override
    public List<UsuarioDTO> buscarPorApellido(String apellido) {
        String a = normalizarLike(apellido); validarMinimo(a, 2, "El apellido debe tener al menos 2 caracteres");
        return usuarioRepository.findByApellidoContainingIgnoreCase(a).stream().map(this::entityToDTO).toList();
    }

    /** Busca por nombre y apellido (like ambos). */
    @Override
    public List<UsuarioDTO> buscarPorNombreYApellido(String nombre, String apellido) {
        String n = normalizarLike(nombre), a = normalizarLike(apellido);
        if (n.isBlank() && a.isBlank()) throw new ReglaNegocioException("Debe especificar nombre y/o apellido");
        if (n.isBlank()) return buscarPorApellido(a);
        if (a.isBlank()) return buscarPorNombre(n);
        validarMinimo(n, 2, "El nombre debe tener al menos 2 caracteres");
        validarMinimo(a, 2, "El apellido debe tener al menos 2 caracteres");
        return usuarioRepository.findByNombreContainingIgnoreCaseAndApellidoContainingIgnoreCase(n, a)
                .stream().map(this::entityToDTO).toList();
    }

    /** Lista por rol. */
    @Override
    public List<UsuarioDTO> buscarPorRol(com.progra.tesis.fjchanataxi.enums.Rol rol) {
        if (rol == null) throw new ReglaNegocioException("El rol es obligatorio");
        return usuarioRepository.findByRol(rol).stream().map(this::entityToDTO).toList();
    }

    /** Lista por estado. */
    @Override
    public List<UsuarioDTO> buscarPorEstado(com.progra.tesis.fjchanataxi.enums.EstadoUsuario estado) {
        if (estado == null) throw new ReglaNegocioException("El estado es obligatorio");
        return usuarioRepository.findByEstado(estado).stream().map(this::entityToDTO).toList();
    }

    /** Búsqueda libre (nombre, apellido, email, cédula). Tokeniza y quita duplicados. */
    @Override
    public List<UsuarioDTO> buscarTextoLibre(String q) {
        String s = normalizarLike(q); validarMinimo(s, 2, "Mínimo 2 caracteres");
        String[] tokens = s.split("\\s+");
        var acum = new ArrayList<Usuario>();
        for (String t : tokens) {
            if (t.length() < 2) continue;
            List<Usuario> parc = usuarioRepository.searchNombreApellidoEmailCedula(t);
            for (Usuario u : parc) if (!acum.contains(u)) acum.add(u);
        }
        return acum.stream().map(this::entityToDTO).toList();
    }

    // ---------- helpers de mapeo y validación ----------
    private Usuario dtoToEntity(UsuarioDTO dto, Usuario e) {
        if (dto.getNombre() != null) e.setNombre(dto.getNombre().trim());
        if (dto.getApellido() != null) e.setApellido(dto.getApellido().trim());
        if (dto.getCedula() != null) e.setCedula(limpiar(dto.getCedula()));
        if (dto.getNumeroCelular() != null) e.setNumeroCelular(dto.getNumeroCelular());
        if (dto.getEmail() != null) e.setEmail(limpiar(dto.getEmail()).toLowerCase());
        if (dto.getPassword() != null) e.setPassword(dto.getPassword());
        if (dto.getRol() != null) e.setRol(dto.getRol());
        if (dto.getEstado() != null) e.setEstado(dto.getEstado());
        return e;
    }

    private UsuarioRespuestaDTO entityToDTO(Usuario e) {
        return UsuarioRespuestaDTO.builder()
                .id(e.getId()).nombre(e.getNombre()).apellido(e.getApellido())
                .cedula(e.getCedula()).numeroCelular(e.getNumeroCelular())
                .email(e.getEmail()).rol(e.getRol()).estado(e.getEstado()).build();
    }

    private String limpiar(String s) { return s == null ? "" : s.trim().replaceAll("\\s+", " "); }

    private String normalizarLike(String s) {
        String base = limpiar(s); String nfd = Normalizer.normalize(base, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}", "");
    }

    private void validarMinimo(String s, int min, String msg) {
        if (s == null || s.length() < min) throw new ReglaNegocioException(msg);
    }
}
