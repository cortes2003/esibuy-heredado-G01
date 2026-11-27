import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { AlertasService } from '../alertas.service';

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
  private readonly elemento = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly campana = viewChild<ElementRef<HTMLButtonElement>>('campana');
  private readonly cerrarBoton = viewChild<ElementRef<HTMLButtonElement>>('cerrarBoton');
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
    });
  }

  marcarTodasComoLeidas(): void {
    this.servicio.marcarTodasComoLeidas().subscribe({
      next: () => {
        queueMicrotask(() => {
          this.cerrarBoton()?.nativeElement.focus();
        });
      },
    });
  }
}