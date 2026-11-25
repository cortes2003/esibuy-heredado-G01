import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { EstadisticasValoraciones } from './estadisticas-valoraciones';

const URL = 'http://localhost:8080/api/vendedor/estadisticas/valoraciones';

describe('CP-EST-12 · Pantalla de valoraciones', () => {
  it('muestra los indicadores y las dos tablas, y alterna las barras tras reintentar', () => {
    TestBed.configureTestingModule({
      imports: [EstadisticasValoraciones],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(EstadisticasValoraciones);
    const pantalla = fixture.nativeElement as HTMLElement;
    const http = TestBed.inject(HttpTestingController);

    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Internal Server Error' });
    fixture.detectChanges();
    expect(pantalla.querySelector('[role="alert"]')?.textContent).toContain('No se han podido cargar');
    pantalla.querySelector<HTMLButtonElement>('.estado-pantalla button')!.click();
    fixture.detectChanges();
    expect(pantalla.querySelector('[role="status"]')?.textContent).toContain('Cargando');

    const mejor = { idProducto: 'p1', nombre: 'Primero', media: 4.75, numeroValoraciones: 4 };
    const peor = { idProducto: 'p2', nombre: 'Segundo', media: 1.5, numeroValoraciones: 2 };
    http.expectOne(URL).flush({
      mejorValorados: [mejor, peor],
      peorValorados: [peor, mejor],
      mediaGlobal: 3.67,
      totalValoraciones: 6,
      productosValorados: 2,
    });
    fixture.detectChanges();

    const indicadores = Array.from(pantalla.querySelectorAll('.resumen dd'), (dd) => dd.textContent?.trim());
    expect(indicadores[0]).toContain('3,67 / 5');
    expect(indicadores.slice(1)).toEqual(['2', '6']);
    const tablas = Array.from(pantalla.querySelectorAll('table'));
    expect(tablas.map((tabla) => tabla.caption?.textContent?.trim())).toEqual([
      'Top 10 mejor valorados',
      'Top 10 peor valorados',
    ]);
    expect(tablas[0].tBodies[0].rows[0].cells[2].textContent?.trim()).toBe('4,75');
    expect(tablas[0].tBodies[0].rows[0].cells[3].textContent?.trim()).toBe('4');
    expect(pantalla.querySelector('.nombre-barra')?.textContent?.trim()).toBe('Primero');

    const boton = pantalla.querySelectorAll<HTMLButtonElement>('.selector button')[1];
    boton.click();
    fixture.detectChanges();
    expect(boton.getAttribute('aria-pressed')).toBe('true');
    expect(pantalla.querySelector('.nombre-barra')?.textContent?.trim()).toBe('Segundo');
    expect(pantalla.querySelectorAll('table')).toHaveLength(2);
    http.verify();
  });
});
