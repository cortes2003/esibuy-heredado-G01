package com.esibuy.esibuy_backend.servicio;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO;
import com.esibuy.esibuy_backend.dto.EstadisticasProductosVendidosDTO.ProductoVendido;
import com.esibuy.esibuy_backend.repositorio.RepositorioVentasVendedor;

@Service
public class ServicioEstadisticasVendedor {

    private static final int LIMITE = 10;

    private final RepositorioVentasVendedor repositorioVentas;

    // El calculo abarca el historial completo, sin filtro de fechas
    public ServicioEstadisticasVendedor(RepositorioVentasVendedor repositorioVentas) {
        this.repositorioVentas = repositorioVentas;
    }

    public EstadisticasProductosVendidosDTO consultar(String idVendedor) {
        ObjectId vendedor = new ObjectId(idVendedor);
        return new EstadisticasProductosVendidosDTO(
                clasificar(vendedor, Sort.Direction.DESC),
                clasificar(vendedor, Sort.Direction.ASC));
    }

    private List<ProductoVendido> clasificar(ObjectId vendedor, Sort.Direction orden) {
        return repositorioVentas.clasificar(vendedor, orden, LIMITE).stream()
                .map(venta -> new ProductoVendido(venta.idProducto(), venta.nombre(), venta.unidadesVendidas()))
                .toList();
    }
}
