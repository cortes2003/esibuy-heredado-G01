import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { API_URL } from '../core/api';
import { AuthService } from '../core/auth.service';
import { Observable } from 'rxjs';

export interface Alerta {
  id: string;
  idProducto: string;
  tipo: 'BAJADA_PRECIO' | 'NUEVO_PRODUCTO' | 'DISPONIBILIDAD';
  mensaje: string;
  fecha: string;
  leida: boolean;
  precioAnterior?: number | null;
  precioNuevo?: number | null;
}

export interface RespuestaAlertas {
  alertas: Alerta[];
  noLeidas: number;
}

@Injectable({ providedIn: 'root' })
export class AlertasService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = `${inject(API_URL)}/api/cliente/alertas`;
  private readonly revision = signal(0);
  private readonly estado = signal({
    propietario: '',
    cargando: false,
    error: false,
    respuesta: { alertas: [], noLeidas: 0 } as RespuestaAlertas,
  });
  private readonly propietario = computed(() => {
    const usuario = this.auth.usuario();
    return usuario?.rol === 'CLIENTE' || usuario?.rol === 'PREMIUM' ? usuario.id : '';
  });
  readonly alertas = computed(() =>
    this.estado().propietario === this.propietario() ? this.estado().respuesta.alertas : [],
  );
  readonly noLeidas = computed(() =>
    this.estado().propietario === this.propietario() ? this.estado().respuesta.noLeidas : 0,
  );
  readonly cargando = computed(
    () =>
      !!this.propietario() &&
      (this.estado().propietario !== this.propietario() || this.estado().cargando),
  );
  readonly error = computed(
    () => this.estado().propietario === this.propietario() && this.estado().error,
  );

  private readonly cargarSesion = effect((onCleanup) => {
    const propietario = this.propietario();
    this.revision();
    this.estado.set({
      propietario,
      cargando: !!propietario,
      error: false,
      respuesta: { alertas: [], noLeidas: 0 },
    });
    if (!propietario) return;
    const peticion = this.http.get<RespuestaAlertas>(this.url).subscribe({
      next: (respuesta) =>
        this.estado.set({ propietario, cargando: false, error: false, respuesta }),
      error: () =>
        this.estado.set({
          propietario,
          cargando: false,
          error: true,
          respuesta: { alertas: [], noLeidas: 0 },
        }),
    });
    onCleanup(() => peticion.unsubscribe());
  });

  recargar(): void {
    this.revision.update((valor) => valor + 1);
  }

  eliminarAlerta(idAlerta: string): Observable<void> {
    return this.http.delete<void>(
      `${this.url}/${encodeURIComponent(idAlerta)}`,
    );
  }

  eliminarLeidas(): Observable<void> {
    return this.http.delete<void>(`${this.url}/leidas`);
  }

}
