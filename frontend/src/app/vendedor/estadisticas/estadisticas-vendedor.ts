import { HttpErrorResponse } from '@angular/common/http';
import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { EstadisticasProductosVendidos, EstadisticasVendedorService } from './estadisticas-vendedor.service';

@Component({
  selector: 'app-estadisticas-vendedor',
  imports: [DecimalPipe, NgTemplateOutlet, RouterLink],
  templateUrl: './estadisticas-vendedor.html',
  styleUrls: [
    '../../admin/admin-shared.css',
    '../vendedor-shared.css',
    '../mis-productos/mis-productos.css',
    './estadisticas-vendedor.css',
  ],
})
export class EstadisticasVendedor implements OnInit {
  private readonly servicio = inject(EstadisticasVendedorService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly estadisticas = signal<EstadisticasProductosVendidos | null>(null);
  protected readonly error = signal('');

  protected readonly seleccion = signal<'masVendidos' | 'menosVendidos'>('masVendidos');
  protected readonly comparativa = computed(() => this.estadisticas()?.[this.seleccion()] ?? []);
  protected readonly escalaUnidades = computed(() =>
    Math.max(1, this.estadisticas()?.masVendidos[0]?.unidadesVendidas ?? 0),
  );
  protected readonly unidadesTop = computed(() =>
    this.estadisticas()?.masVendidos.reduce((total, fila) => total + fila.unidadesVendidas, 0) ?? 0,
  );

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.error.set('');
    this.servicio.consultar().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (datos) => {
        this.seleccion.set(datos.masVendidos.length ? 'masVendidos' : 'menosVendidos');
        this.estadisticas.set(datos);
      },
      error: (error: HttpErrorResponse) => this.error.set(
        error.status === 0
          ? 'No se puede conectar con el servidor.'
          : 'No se han podido cargar las estadísticas.',
      ),
    });
  }
}
