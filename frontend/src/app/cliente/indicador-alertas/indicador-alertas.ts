import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AlertasService } from '../alertas.service';

@Component({
  selector: 'app-indicador-alertas',
  imports: [DatePipe, RouterLink],
  templateUrl: './indicador-alertas.html',
  styleUrl: './indicador-alertas.css',
  host: {
    '(document:keydown.escape)': 'cerrar()',
    '(document:click)': 'cerrarFuera($event)',
  },
})
export class IndicadorAlertas {
  readonly servicio = inject(AlertasService);
  private readonly elemento = inject(ElementRef<HTMLElement>);
  private readonly campana = viewChild<ElementRef<HTMLButtonElement>>('campana');
  readonly abierto = signal(false);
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

  cerrarFuera(evento: MouseEvent): void {
    if (!this.elemento.nativeElement.contains(evento.target as Node)) this.cerrar(false);
  }
}
