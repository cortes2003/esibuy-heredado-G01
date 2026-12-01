import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { formatearPrecio } from '../../vendedor/producto.service';
import { AlertasService, type Alerta } from '../alertas.service';
import { DialogoConfirmacion } from '../../admin/dialogo-confirmacion/dialogo-confirmacion';

@Component({
  selector: 'app-indicador-alertas',
  imports: [DatePipe, RouterLink, DialogoConfirmacion],
  templateUrl: './indicador-alertas.html',
  styleUrl: './indicador-alertas.css',
  host: {
    '(document:keydown.escape)': 'cerrar()',
    '(document:click)': 'cerrarFuera($event)',
    '(document:focusin)': 'cerrarFuera($event)',
  },
})
export class IndicadorAlertas {
  readonly servicio = inject(AlertasService);
  private readonly elemento = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly campana = viewChild<ElementRef<HTMLButtonElement>>('campana');
  private readonly cerrarBoton = viewChild<ElementRef<HTMLButtonElement>>('cerrarBoton');
  private readonly auth = inject(AuthService);
  private readonly propietario = computed(() => this.auth.usuario()?.id);
  readonly abierto = signal(false);
  readonly confirmandoBorrado = signal(false);
  readonly eliminando = signal(false);
  readonly errorEliminacion = signal('');

  private readonly cerrarAlCambiarCuenta = effect(() => {
    this.propietario();
    this.abierto.set(false);
  });

  readonly etiqueta = computed(() => {
    if (this.servicio.cargando()) return 'Notificaciones, cargando';
    if (this.servicio.error()) return 'Notificaciones, no se han podido cargar';
    const numero = this.servicio.noLeidas();
    return numero === 1 ? 'Notificaciones, 1 sin leer' : `Notificaciones, ${numero} sin leer`;
  });

  readonly hayLeidas = computed(() =>
    this.servicio.alertas().some((alerta) => alerta.leida),
  );

  preciosHistoricos(alerta: Alerta): { anterior: string; nuevo: string } | null {
    const anterior = alerta.precioAnterior;
    const nuevo = alerta.precioNuevo;
    if (
      alerta.tipo !== 'BAJADA_PRECIO' ||
      typeof anterior !== 'number' ||
      !Number.isFinite(anterior) ||
      typeof nuevo !== 'number' ||
      !Number.isFinite(nuevo) ||
      nuevo >= anterior
    ) {
      return null;
    }
    return { anterior: formatearPrecio(anterior), nuevo: formatearPrecio(nuevo) };
  }

  cerrar(devolverFoco = true): void {
    if (!this.abierto()) return;
    this.abierto.set(false);
    if (devolverFoco) this.campana()?.nativeElement.focus();
  }

  cerrarFuera(evento: Event): void {
    const raiz: HTMLElement = this.elemento.nativeElement;
    if (!raiz.contains(evento.target as Node)) this.cerrar(false);
  }

  marcarComoLeida(idAlerta: string): void {
    this.servicio.marcarComoLeida(idAlerta).subscribe({
      next: () => {
        queueMicrotask(() => {
          const raiz: HTMLElement = this.elemento.nativeElement;
          const fila = Array.from(
            raiz.querySelectorAll<HTMLLIElement>('.lista-alertas li'),
          ).find((item) => item.dataset['alertaId'] === idAlerta);
          const enlace = fila?.querySelector<HTMLAnchorElement>('a');
          if (enlace) {
            enlace.focus();
          } else {
            this.cerrarBoton()?.nativeElement.focus();
          }
        });
      },
      // El servicio ya muestra el aviso: aquí solo se evita que el error quede sin capturar
      error: () => undefined,
    });
  }

  marcarTodasComoLeidas(): void {
    this.servicio.marcarTodasComoLeidas().subscribe({
      next: () => {
        queueMicrotask(() => {
          this.cerrarBoton()?.nativeElement.focus();
        });
      },
      // El servicio ya muestra el aviso: aquí solo se evita que el error quede sin capturar
      error: () => undefined,
    });
  }

  eliminarAlerta(alerta: Alerta): void {
    if (this.eliminando()) return;

    this.errorEliminacion.set('');
    this.eliminando.set(true);

    this.servicio.eliminarAlerta(alerta.id).subscribe({
      next: () => {
        this.eliminando.set(false);
        this.servicio.recargar();
      },
      error: () => {
        this.eliminando.set(false);
        this.errorEliminacion.set('No se pudo eliminar la notificación.');
      },
    });
  }

  confirmarEliminarLeidas(): void {
    if (this.eliminando()) return;

    this.errorEliminacion.set('');
    this.confirmandoBorrado.set(true);
  }

  cancelarEliminarLeidas(): void {
    if (this.eliminando()) return;
    this.confirmandoBorrado.set(false);
  }

  eliminarLeidas(): void {
    if (this.eliminando()) return;

    this.errorEliminacion.set('');
    this.eliminando.set(true);

    this.servicio.eliminarLeidas().subscribe({
      next: () => {
        this.eliminando.set(false);
        this.confirmandoBorrado.set(false);
        this.servicio.recargar();
      },
      error: () => {
        this.eliminando.set(false);
        this.errorEliminacion.set('No se pudieron eliminar las notificaciones leídas.');
      },
    });
  }
}