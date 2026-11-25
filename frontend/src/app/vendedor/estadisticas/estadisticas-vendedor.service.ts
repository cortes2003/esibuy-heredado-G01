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

export interface ProductoValorado {
  idProducto: string;
  nombre: string;
  media: number;
  numeroValoraciones: number;
}

export interface RankingValoraciones {
  mejorValorados: ProductoValorado[];
  peorValorados: ProductoValorado[];
  mediaGlobal: number | null;
  totalValoraciones: number;
  productosValorados: number;
}

@Injectable({ providedIn: 'root' })
export class EstadisticasVendedorService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_URL)}/api/vendedor/estadisticas`;

  consultar() {
    return this.http.get<EstadisticasProductosVendidos>(`${this.url}/productos-vendidos`);
  }

  consultarValoraciones() {
    return this.http.get<RankingValoraciones>(`${this.url}/valoraciones`);
  }
}
