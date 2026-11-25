import { DatePipe } from '@angular/common';
import { Component, ElementRef, computed, effect, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { AlertasService } from '../alertas.service';
import { DialogoConfirmacion } from '../../admin/dialogo-confirmacion/dialogo-confirmacion';
import { Alerta } from '../alertas.service';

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

  cerrar(devolverFoco = true): void {
    if (!this.abierto()) return;
    this.abierto.set(false);
    if (devolverFoco) this.campana()?.nativeElement.focus();
  }

  cerrarFuera(evento: Event): void {
    if (!this.elemento.nativeElement.contains(evento.target as Node)) this.cerrar(false);
  }


  readonly confirmandoBorrado = signal(false);
  readonly eliminando = signal(false);
  readonly errorEliminacion = signal('');

  readonly hayLeidas = computed(() =>
    this.servicio.alertas().some((alerta) => alerta.leida),
  );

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
