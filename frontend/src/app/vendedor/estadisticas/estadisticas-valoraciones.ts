import { DecimalPipe, NgTemplateOutlet, registerLocaleData } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import localeEs from '@angular/common/locales/es';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { EstadisticasVendedorService, RankingValoraciones } from './estadisticas-vendedor.service';

registerLocaleData(localeEs);

@Component({
  selector: 'app-estadisticas-valoraciones',
  imports: [DecimalPipe, NgTemplateOutlet, RouterLink],
  templateUrl: './estadisticas-valoraciones.html',
  styleUrls: [
    '../../admin/admin-shared.css',
    '../vendedor-shared.css',
    '../mis-productos/mis-productos.css',
    './estadisticas-vendedor.css',
    './estadisticas-valoraciones.css',
  ],
})
export class EstadisticasValoraciones implements OnInit {
  private readonly servicio = inject(EstadisticasVendedorService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly escala = 5;
  protected readonly datos = signal<RankingValoraciones | null>(null);
  protected readonly error = signal('');
  protected readonly seleccion = signal<'mejorValorados' | 'peorValorados'>('mejorValorados');
  protected readonly comparativa = computed(() => this.datos()?.[this.seleccion()] ?? []);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.error.set('');
    this.servicio
      .consultarValoraciones()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (datos) => this.datos.set(datos),
        error: (error: HttpErrorResponse) => {
          switch (error.status) {
            case 0:
              this.error.set('No se puede conectar con el servidor.');
              break;
            case 401:
              this.error.set('Inicia sesión para consultar tus estadísticas.');
              break;
            case 403:
              this.error.set('No tienes permiso para consultar estas estadísticas.');
              break;
            default:
              this.error.set('No se han podido cargar las estadísticas de valoraciones.');
          }
        },
      });
  }
}
