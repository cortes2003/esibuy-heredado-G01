package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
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
    // HU-01 requiere inyectar el reloj. El calculo abarca todo el historial.
    private final Clock reloj;

    public ServicioEstadisticasVendedor(RepositorioVentasVendedor repositorioVentas, Clock reloj) {
        this.repositorioVentas = repositorioVentas;
        this.reloj = reloj;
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
