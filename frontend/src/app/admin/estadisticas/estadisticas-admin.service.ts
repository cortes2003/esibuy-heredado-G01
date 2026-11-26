import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import { API_URL } from '../../core/api';
import type { ProductoValorado } from '../../vendedor/estadisticas/estadisticas-vendedor.service';

interface ProductoVendido {
  idProducto: string;
  nombre: string;
  nombreVendedor: string;
  unidadesVendidas: number;
}

interface VendedorValorado {
  idVendedor: string;
  nombre: string;
  media: number;
}

export interface RankingsAdmin {
  ventas: { productosMasVendidos: ProductoVendido[] };
  valoraciones: { productosMejorValorados: ProductoValorado[] };
  vendedores: { vendedoresMejorValorados: VendedorValorado[] };
}

@Injectable({ providedIn: 'root' })
export class EstadisticasAdminService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_URL)}/api/admin/estadisticas`;

  consultar() {
    return this.http.get<RankingsAdmin>(this.url);
  }
}
