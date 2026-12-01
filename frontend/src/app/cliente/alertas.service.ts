import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { EMPTY, Observable, finalize, of, tap } from 'rxjs';
import { API_URL } from '../core/api';
import { AuthService } from '../core/auth.service';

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
  private readonly estadoMarcando = signal({
    propietario: '',
    ids: new Set<string>(),
  });
  private readonly estadoMarcandoTodas = signal({
    propietario: '',
    activo: false,
  });
  private readonly estadoErrorAccion = signal({
    propietario: '',
    activo: false,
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
  readonly marcandoTodas = computed(
    () =>
      this.estadoMarcandoTodas().propietario === this.propietario() &&
      this.estadoMarcandoTodas().activo,
  );
  readonly errorAccion = computed(
    () =>
      this.estadoErrorAccion().propietario === this.propietario() &&
      this.estadoErrorAccion().activo,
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
    this.estadoMarcando.set({ propietario, ids: new Set() });
    this.estadoMarcandoTodas.set({ propietario, activo: false });
    this.estadoErrorAccion.set({ propietario, activo: false });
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

  estaMarcando(idAlerta: string): boolean {
    if (this.marcandoTodas()) return true;
    const actual = this.estadoMarcando();
    return actual.propietario === this.propietario() && actual.ids.has(idAlerta);
  }

  marcarComoLeida(idAlerta: string): Observable<RespuestaAlertas> {
    const propietario = this.propietario();
    if (!propietario) return EMPTY;
    const actual = this.estado();
    if (actual.propietario === propietario) {
      const existente = actual.respuesta.alertas.find((alerta) => alerta.id === idAlerta);
      if (existente?.leida) return of(actual.respuesta);
    }
    if (this.estaMarcando(idAlerta)) return EMPTY;
    this.actualizarMarcando(propietario, idAlerta, true);
    this.estadoErrorAccion.set({ propietario, activo: false });
    return this.http
      .patch<RespuestaAlertas>(`${this.url}/${encodeURIComponent(idAlerta)}/leida`, null)
      .pipe(
        tap({
          next: (respuesta) => {
            if (this.propietario() !== propietario) return;
            this.estado.set({ propietario, cargando: false, error: false, respuesta });
            this.estadoErrorAccion.set({ propietario, activo: false });
          },
          error: () => {
            if (this.propietario() !== propietario) return;
            this.estadoErrorAccion.set({ propietario, activo: true });
          },
        }),
        finalize(() => this.actualizarMarcando(propietario, idAlerta, false)),
      );
  }

  marcarTodasComoLeidas(): Observable<RespuestaAlertas> {
    const propietario = this.propietario();
    if (!propietario) return EMPTY;
    const actual = this.estado();
    if (
      actual.propietario === propietario &&
      !actual.cargando &&
      !actual.error &&
      actual.respuesta.noLeidas === 0
    ) {
      return of(actual.respuesta);
    }
    if (this.marcandoTodas()) return EMPTY;
    this.estadoMarcandoTodas.set({ propietario, activo: true });
    this.estadoErrorAccion.set({ propietario, activo: false });
    return this.http.patch<RespuestaAlertas>(`${this.url}/leidas`, null).pipe(
      tap({
        next: (respuesta) => {
          if (this.propietario() !== propietario) return;
          this.estado.set({ propietario, cargando: false, error: false, respuesta });
          this.estadoErrorAccion.set({ propietario, activo: false });
        },
        error: () => {
          if (this.propietario() !== propietario) return;
          this.estadoErrorAccion.set({ propietario, activo: true });
        },
      }),
      finalize(() => {
        if (this.estadoMarcandoTodas().propietario === propietario) {
          this.estadoMarcandoTodas.set({ propietario, activo: false });
        }
      }),
    );
  }

  private actualizarMarcando(propietario: string, idAlerta: string, activo: boolean): void {
    this.estadoMarcando.update((actual) => {
      if (actual.propietario !== propietario) return actual;
      const ids = new Set(actual.ids);
      if (activo) ids.add(idAlerta);
      else ids.delete(idAlerta);
      return { propietario, ids };
    });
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
