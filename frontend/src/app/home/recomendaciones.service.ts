import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API_URL } from '../core/api';
import { ProductoCliente } from '../cliente/catalogo.service';

@Injectable({ providedIn: 'root' })
export class RecomendacionesService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(API_URL);
  obtener(personalizadas: boolean) {
    return this.http.get<ProductoCliente[]>(`${this.api}/api/${personalizadas ? 'cliente' : 'public'}/recomendaciones`);
  }
  registrarBusqueda(terminos: string) {
    return this.http.post<void>(`${this.api}/api/cliente/busquedas`, { terminos });
  }
}
