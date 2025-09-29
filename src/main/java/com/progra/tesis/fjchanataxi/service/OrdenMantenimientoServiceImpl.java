package com.progra.tesis.fjchanataxi.service;

import com.progra.tesis.fjchanataxi.dto.*;
import com.progra.tesis.fjchanataxi.enums.EstadoAlerta;
import com.progra.tesis.fjchanataxi.enums.EstadoOrden;
import com.progra.tesis.fjchanataxi.enums.EstadoTarea;
import com.progra.tesis.fjchanataxi.enums.TipoAlerta;
import com.progra.tesis.fjchanataxi.enums.TipoOrden;
import com.progra.tesis.fjchanataxi.model.*;
import com.progra.tesis.fjchanataxi.repository.*;
import com.progra.tesis.fjchanataxi.service.exception.ReglaNegocioException;
import com.progra.tesis.fjchanataxi.service.exception.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Lógica de negocio para Órdenes de Mantenimiento. */
@Service @RequiredArgsConstructor
public class OrdenMantenimientoServiceImpl implements OrdenMantenimientoService {

    private static final BigDecimal IVA_DEFAULT = new BigDecimal("12.00");

    private final OrdenMantenimientoRepository ordenRepo;
    private final VehiculoRepository vehiculoRepo;
    private final PlanMantenimientoRepository planRepo;
    private final UsuarioRepository usuarioRepo;
    private final TareaRepository tareaRepo;
    private final RepuestoUsadoRepository repuestoRepo;
    private final AlertaRepository alertaRepo;

    /** Crea una OM y opcionalmente añade tareas. Recalcula totales. */
    @Override
    public OrdenDTO crear(OrdenDTO dto) {
        if (dto.getCodigo() == null || dto.getCodigo().isBlank()) {
            throw new ReglaNegocioException("El código es obligatorio");
        }
        if (ordenRepo.findByCodigo(dto.getCodigo().trim()).isPresent())
            throw new ReglaNegocioException("Código de orden ya existe");

        if (dto.getVehiculoId() == null) {
            throw new ReglaNegocioException("El vehículo es obligatorio");
        }
        Vehiculo vehiculo = vehiculoRepo.findById(dto.getVehiculoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Vehículo no existe"));
        PlanMantenimiento plan = (dto.getPlanId() != null)
                ? planRepo.findById(dto.getPlanId()).orElseThrow(() -> new RecursoNoEncontradoException("Plan no existe"))
                : null;
        Usuario creadoPor = (dto.getCreadoPorId() != null)
                ? usuarioRepo.findById(dto.getCreadoPorId()).orElseThrow(() -> new RecursoNoEncontradoException("Usuario (creadoPor) no existe"))
                : null;
        Usuario responsable = (dto.getResponsableId() != null)
                ? usuarioRepo.findById(dto.getResponsableId()).orElseThrow(() -> new RecursoNoEncontradoException("Usuario (responsable) no existe"))
                : null;

        OrdenMantenimiento om = new OrdenMantenimiento();
        om.setCodigo(dto.getCodigo().trim());
        om.setTipo(dto.getTipo() != null ? dto.getTipo() : TipoOrden.CORRECTIVO);
        om.setEstado(dto.getEstado() != null ? dto.getEstado() : EstadoOrden.ABIERTA);
        om.setVehiculo(vehiculo);
        om.setPlan(plan);
        om.setCreadoPor(creadoPor);
        om.setResponsable(responsable);
        om.setFechaApertura(dto.getFechaApertura() != null ? dto.getFechaApertura() : LocalDateTime.now());
        om.setFechaCierre(dto.getFechaCierre());

        om.setTotalManoObra(BigDecimal.ZERO);
        om.setTotalRepuestos(BigDecimal.ZERO);
        om.setSubtotal(BigDecimal.ZERO);
        om.setIvaPorc(dto.getIvaPorc() != null ? dto.getIvaPorc() : IVA_DEFAULT);
        om.setIvaValor(BigDecimal.ZERO);
        om.setTotal(BigDecimal.ZERO);
        om = ordenRepo.save(om);

        if (dto.getTareas() != null) {
            for (TareaDTO t : dto.getTareas()) agregarTareaInterno(om, t);
        }

        recalcularTotales(om);
        return entityToDTO(ordenRepo.save(om));
    }

    /** Obtiene detalle de la orden por id. */
    @Override public OrdenDTO obtener(Long id) {
        return ordenRepo.findById(id).map(this::entityToDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("Orden no encontrada"));
    }

    /** Lista todas las órdenes. */
    @Override public List<OrdenDTO> listar() {
        return ordenRepo.findAll().stream().map(this::entityToDTO).toList();
    }

    /** Elimina una orden por id (si tu negocio lo permite). */
    @Override public void eliminar(Long id) {
        OrdenMantenimiento om = ordenRepo.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Orden no encontrada"));
        ordenRepo.delete(om);
    }

    /** Agrega una tarea a la OM y recalcula totales. */
    @Override
    public TareaDTO agregarTarea(Long ordenId, TareaDTO dto) {
        OrdenMantenimiento om = ordenRepo.findById(ordenId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Orden no encontrada"));
        Tarea t = agregarTareaInterno(om, dto);
        recalcularTotales(om); ordenRepo.save(om);
        return tareaToDTO(t);
    }

    /** Agrega un repuesto a una tarea y recalcula totales de la OM. */
    @Override
    public RepuestoUsadoDTO agregarRepuesto(Long tareaId, RepuestoUsadoDTO dto) {
        Tarea t = tareaRepo.findById(tareaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarea no encontrada"));
        RepuestoUsado r = new RepuestoUsado();
        r.setTarea(t);
        r.setDescripcion(dto.getDescripcion());
        r.setCantidad(dto.getCantidad());
        r.setCostoUnitario(dto.getCostoUnitario());
        r = repuestoRepo.save(r);

        OrdenMantenimiento om = t.getOrden();
        recalcularTotales(om); ordenRepo.save(om);
        return repuestoToDTO(r);
    }

    /** Cierra la OM: recalcula totales, marca como CERRADA y atiende alertas de KM del plan. */
    @Override
    public OrdenDTO cerrar(Long ordenId, OrdenDTO dto) {
        if (ordenId == null || ordenId <= 0) {
            throw new ReglaNegocioException("El identificador de la orden es obligatorio");
        }
        OrdenMantenimiento om = ordenRepo.findById(ordenId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Orden no encontrada"));
        if (om.getEstado() == EstadoOrden.CERRADA)
            throw new ReglaNegocioException("La orden ya está cerrada");

        recalcularTotales(om);
        om.setFechaCierre(dto.getFechaCierre() != null ? dto.getFechaCierre() : LocalDateTime.now());
        om.setEstado(EstadoOrden.CERRADA);
        ordenRepo.save(om);

        if (om.getTipo() == TipoOrden.PREVENTIVO && om.getPlan() != null) {
            actualizarPlanDespuesDeOrden(om);
            var pendientes = alertaRepo.findByVehiculoIdAndEstadoOrderByFechaProgramadaAsc(
                    om.getVehiculo().getId(), EstadoAlerta.PENDIENTE);
            for (Alerta a : pendientes) {
                if (a.getPlan() != null
                        && a.getPlan().getId().equals(om.getPlan().getId())
                        && a.getTipo() == TipoAlerta.KILOMETRAJE) {
                    a.setEstado(EstadoAlerta.ATENDIDA);
                    a.setOrdenAtendida(om);
                    alertaRepo.save(a);
                }
            }
        }
        return entityToDTO(om);
    }

    // ---- búsquedas ----
    @Override
    public OrdenDTO buscarPorCodigoExacto(String codigo) {
        String c = codigo == null ? "" : codigo.trim();
        return ordenRepo.findByCodigo(c).map(this::entityToDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe orden con ese código"));
    }

    @Override public List<OrdenDTO> listarPorVehiculo(Long vehiculoId) {
        return ordenRepo.findByVehiculoIdOrderByFechaAperturaDesc(vehiculoId).stream().map(this::entityToDTO).toList();
    }

    @Override public List<OrdenDTO> listarPorPlan(Long planId) {
        return ordenRepo.findByPlanIdOrderByFechaAperturaDesc(planId).stream().map(this::entityToDTO).toList();
    }

    @Override public List<OrdenDTO> listarPorEstado(EstadoOrden estado) {
        return ordenRepo.findByEstadoOrderByFechaAperturaDesc(estado).stream().map(this::entityToDTO).toList();
    }

    @Override public List<OrdenDTO> listarPorTipo(TipoOrden tipo) {
        return ordenRepo.findByTipoOrderByFechaAperturaDesc(tipo).stream().map(this::entityToDTO).toList();
    }

    @Override public List<OrdenDTO> listarPorResponsable(Long usuarioId, EstadoOrden soloEstado) {
        if (soloEstado != null)
            return ordenRepo.findByResponsableIdAndEstadoOrderByFechaAperturaDesc(usuarioId, soloEstado)
                    .stream().map(this::entityToDTO).toList();
        return ordenRepo.findByResponsableIdOrderByFechaAperturaDesc(usuarioId)
                .stream().map(this::entityToDTO).toList();
    }

    @Override public List<OrdenDTO> listarPorRangoApertura(LocalDateTime desde, LocalDateTime hasta, EstadoOrden estado) {
        if (estado != null)
            return ordenRepo.findByEstadoAndFechaAperturaBetweenOrderByFechaAperturaDesc(estado, desde, hasta)
                    .stream().map(this::entityToDTO).toList();
        return ordenRepo.findByFechaAperturaBetweenOrderByFechaAperturaDesc(desde, hasta)
                .stream().map(this::entityToDTO).toList();
    }

    /** Calcula sumatoria de totales para reporte/estadística. */
    @Override
    public OrdenDTO resumenTotalesPorRango(LocalDateTime desde, LocalDateTime hasta, EstadoOrden estado) {
        var lista = listarPorRangoApertura(desde, hasta, estado);
        var manoObra = lista.stream().map(OrdenDTO::getTotalManoObra).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var repuestos = lista.stream().map(OrdenDTO::getTotalRepuestos).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var subtotal = lista.stream().map(OrdenDTO::getSubtotal).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var iva = lista.stream().map(OrdenDTO::getIvaValor).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var total = lista.stream().map(OrdenDTO::getTotal).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return OrdenDTO.builder()
                .cantidad(lista.size())
                .totalManoObra(manoObra)
                .totalRepuestos(repuestos)
                .subtotal(subtotal)
                .ivaValor(iva)
                .total(total)
                .build();
    }

    // ---- helpers internos ----
    private Tarea agregarTareaInterno(OrdenMantenimiento om, TareaDTO dto) {
        Tarea t = new Tarea();
        t.setOrden(om);
        if (dto.getAsignadoAId() != null) {
            Usuario tecnico = usuarioRepo.findById(dto.getAsignadoAId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Técnico no existe"));
            t.setAsignadoA(tecnico);
        }
        t.setEstado(dto.getEstado() != null ? dto.getEstado() : EstadoTarea.PENDIENTE);
        t.setDescripcion(dto.getDescripcion());
        t.setHoras(dto.getHoras());
        t.setCostoManoObra(dto.getCostoManoObra());
        t = tareaRepo.save(t);

        if (dto.getRepuestos() != null && !dto.getRepuestos().isEmpty()) {
            List<RepuestoUsado> items = new ArrayList<>();
            for (RepuestoUsadoDTO rDto : dto.getRepuestos()) {
                RepuestoUsado r = new RepuestoUsado();
                r.setTarea(t);
                r.setDescripcion(rDto.getDescripcion());
                r.setCantidad(rDto.getCantidad());
                r.setCostoUnitario(rDto.getCostoUnitario());
                items.add(repuestoRepo.save(r));
            }
            t.setRepuestos(items);
        }
        return t;
    }

    private void recalcularTotales(OrdenMantenimiento om) {
        BigDecimal manoObra = nvl(ordenRepo.getSumaManoObra(om.getId()));
        BigDecimal repuestos = nvl(ordenRepo.getSumaRepuestos(om.getId()));
        BigDecimal subtotal = manoObra.add(repuestos);

        BigDecimal ivaPorc = (om.getIvaPorc() == null || om.getIvaPorc().compareTo(BigDecimal.ZERO) == 0)
                ? IVA_DEFAULT : om.getIvaPorc();
        BigDecimal ivaValor = subtotal.multiply(ivaPorc).divide(new BigDecimal("100"));

        om.setTotalManoObra(manoObra);
        om.setTotalRepuestos(repuestos);
        om.setSubtotal(subtotal);
        om.setIvaPorc(ivaPorc);
        om.setIvaValor(ivaValor);
        om.setTotal(subtotal.add(ivaValor));
    }

    private void actualizarPlanDespuesDeOrden(OrdenMantenimiento om) {
        PlanMantenimiento p = om.getPlan();
        boolean mod = false;
        if (p.getFrecuenciaKm() != null && om.getVehiculo().getKmActual() != null) {
            p.setProximoKm(om.getVehiculo().getKmActual().intValue() + p.getFrecuenciaKm());
            mod = true;
        }
        if (p.getFrecuenciaDias() != null && om.getFechaCierre() != null) {
            p.setProximaFecha(om.getFechaCierre().toLocalDate().plusDays(p.getFrecuenciaDias()));
            mod = true;
        }
        if (mod) planRepo.save(p);
    }

    private BigDecimal nvl(BigDecimal v) { return v != null ? v : BigDecimal.ZERO; }

    private OrdenDTO entityToDTO(OrdenMantenimiento e) {
        return OrdenDTO.builder()
                .id(e.getId()).codigo(e.getCodigo()).tipo(e.getTipo()).estado(e.getEstado())
                .vehiculoId(e.getVehiculo().getId()).vehiculoPlaca(e.getVehiculo().getPlaca())
                .planId(e.getPlan() != null ? e.getPlan().getId() : null)
                .planNombre(e.getPlan() != null ? e.getPlan().getNombre() : null)
                .creadoPorId(e.getCreadoPor() != null ? e.getCreadoPor().getId() : null)
                .creadoPorNombre(e.getCreadoPor() != null ? e.getCreadoPor().getNombre() + " " + e.getCreadoPor().getApellido() : null)
                .responsableId(e.getResponsable() != null ? e.getResponsable().getId() : null)
                .responsableNombre(e.getResponsable() != null ? e.getResponsable().getNombre() + " " + e.getResponsable().getApellido() : null)
                .fechaApertura(e.getFechaApertura()).fechaCierre(e.getFechaCierre())
                .totalManoObra(e.getTotalManoObra()).totalRepuestos(e.getTotalRepuestos())
                .subtotal(e.getSubtotal()).ivaPorc(e.getIvaPorc()).ivaValor(e.getIvaValor()).total(e.getTotal())
                .tareas(e.getTareas() != null ? e.getTareas().stream().map(this::tareaToDTO).toList() : List.of()).build();
    }

    private TareaDTO tareaToDTO(Tarea t) {
        return TareaDTO.builder()
                .id(t.getId()).ordenId(t.getOrden().getId()).estado(t.getEstado())
                .asignadoAId(t.getAsignadoA() != null ? t.getAsignadoA().getId() : null)
                .asignadoANombre(t.getAsignadoA() != null ? t.getAsignadoA().getNombre() + " " + t.getAsignadoA().getApellido() : null)
                .descripcion(t.getDescripcion()).horas(t.getHoras()).costoManoObra(t.getCostoManoObra())
                .repuestos(t.getRepuestos() != null ? t.getRepuestos().stream().map(this::repuestoToDTO).toList() : List.of()).build();
    }

    private RepuestoUsadoDTO repuestoToDTO(RepuestoUsado r) {
        return RepuestoUsadoDTO.builder()
                .id(r.getId()).tareaId(r.getTarea().getId()).descripcion(r.getDescripcion())
                .cantidad(r.getCantidad()).costoUnitario(r.getCostoUnitario()).build();
    }
}
