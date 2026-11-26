import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { formatearPrecio } from '../../vendedor/producto.service';
import { AlertasService, type Alerta } from '../alertas.service';

@Component({
  selector: 'app-indicador-alertas',
  imports: [DatePipe, RouterLink],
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
  private readonly elemento = inject(ElementRef<HTMLElement>);
  private readonly campana = viewChild<ElementRef<HTMLButtonElement>>('campana');
  private readonly auth = inject(AuthService);
  private readonly propietario = computed(() => this.auth.usuario()?.id);
  readonly abierto = signal(false);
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
    if (!this.elemento.nativeElement.contains(evento.target as Node)) this.cerrar(false);
  }
}
