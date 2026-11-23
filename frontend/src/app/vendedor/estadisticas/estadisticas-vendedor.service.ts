import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import { API_URL } from '../../core/api';

export interface ProductoVendido {
  idProducto: string;
  nombre: string;
  unidadesVendidas: number;
}

export interface EstadisticasProductosVendidos {
  masVendidos: ProductoVendido[];
  menosVendidos: ProductoVendido[];
}

@Injectable({ providedIn: 'root' })
export class EstadisticasVendedorService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_URL)}/api/vendedor/estadisticas/productos-vendidos`;

  consultar() {
    return this.http.get<EstadisticasProductosVendidos>(this.url);
  }
}
