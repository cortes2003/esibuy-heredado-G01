import { DecimalPipe, registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { EstadisticasAdminService, RankingsAdmin } from './estadisticas-admin.service';

registerLocaleData(localeEs);

@Component({
  selector: 'app-estadisticas-admin',
  imports: [DecimalPipe],
  templateUrl: './estadisticas-admin.html',
  styleUrls: [
    '../admin-shared.css',
    '../../vendedor/estadisticas/estadisticas-vendedor.css',
    '../../vendedor/estadisticas/estadisticas-valoraciones.css',
    './estadisticas-admin.css',
  ],
})
export class EstadisticasAdmin implements OnInit {
  private readonly servicio = inject(EstadisticasAdminService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly opciones = [
    { clave: 'ventas', titulo: 'Productos más vendidos', vacio: 'Todavía no existen ventas registradas.' },
    { clave: 'valoraciones', titulo: 'Productos mejor valorados', vacio: 'Todavía no existen productos con valoraciones.' },
    { clave: 'vendedores', titulo: 'Vendedores mejor valorados', vacio: 'No hay vendedores con productos valorados.' },
  ] as const;
  protected readonly datos = signal<RankingsAdmin | null>(null);
  protected readonly error = signal('');
  protected readonly seleccion = signal<(typeof this.opciones)[number]>(this.opciones[0]);
  protected readonly barras = computed(() => {
    const datos = this.datos();
    if (!datos) return [];

    switch (this.seleccion().clave) {
      case 'ventas':
        return datos.ventas.productosMasVendidos.map(({ idProducto, nombre, unidadesVendidas }) => ({
          id: idProducto, nombre, valor: unidadesVendidas,
        }));
      case 'valoraciones':
        return datos.valoraciones.productosMejorValorados.map(({ idProducto, nombre, media }) => ({
          id: idProducto, nombre, valor: media,
        }));
      case 'vendedores':
        return datos.vendedores.vendedoresMejorValorados.map(({ idVendedor, nombre, media }) => ({
          id: idVendedor, nombre, valor: media,
        }));
    }
  });
  protected readonly minimo = computed(() => this.seleccion().clave === 'ventas' ? 0 : 1);
  protected readonly maximo = computed(() =>
    this.seleccion().clave === 'ventas' ? (this.barras()[0]?.valor || 1) : 5,
  );

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.error.set('');
    this.servicio.consultar().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (datos) => this.datos.set(datos),
      error: ({ status }) => {
        switch (status) {
          case 401:
            this.error.set('Inicia sesión para consultar las estadísticas.');
            break;
          case 403:
            this.error.set('No tienes permiso para consultar las estadísticas de la plataforma.');
            break;
          default:
            this.error.set('No se han podido cargar las estadísticas. Inténtalo de nuevo.');
        }
      },
    });
  }
}
