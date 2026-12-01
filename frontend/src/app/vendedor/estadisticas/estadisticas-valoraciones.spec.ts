import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { EstadisticasValoraciones } from './estadisticas-valoraciones';

const URL = 'http://localhost:8080/api/vendedor/estadisticas/valoraciones';

describe('CP-EST-12 / CP-EST-13 · Pantalla de valoraciones', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EstadisticasValoraciones],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('muestra los indicadores y las dos tablas, y alterna las barras tras reintentar', () => {
    const fixture = TestBed.createComponent(EstadisticasValoraciones);
    const pantalla = fixture.nativeElement as HTMLElement;
    const http = TestBed.inject(HttpTestingController);

    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Internal Server Error' });
    fixture.detectChanges();
    expect(pantalla.querySelector('[role="alert"]')?.textContent).toContain(
      'No se han podido cargar',
    );
    pantalla.querySelector<HTMLButtonElement>('.estado-pantalla button')!.click();
    fixture.detectChanges();
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');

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

    const indicadores = Array.from(pantalla.querySelectorAll('.resumen dd'), (dd) =>
      dd.textContent?.trim(),
    );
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
  });

  it('presenta las diez filas de cada ranking en el orden del servidor', () => {
    const fixture = TestBed.createComponent(EstadisticasValoraciones);
    const pantalla = fixture.nativeElement as HTMLElement;
    const http = TestBed.inject(HttpTestingController);
    const productos = Array.from({ length: 10 }, (_, indice) => ({
      idProducto: String(indice),
      nombre: `Producto ${indice}`,
      media: 3,
      numeroValoraciones: indice + 1,
    }));
    const inverso = [...productos].reverse();

    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: URL }).flush({
      mejorValorados: productos,
      peorValorados: inverso,
      mediaGlobal: 3,
      totalValoraciones: 55,
      productosValorados: 10,
    });
    fixture.detectChanges();

    const tablas = Array.from(pantalla.querySelectorAll('table'));
    expect(tablas).toHaveLength(2);
    for (const [indice, ranking] of [productos, inverso].entries()) {
      const filas = Array.from(tablas[indice].tBodies[0].rows, (fila) =>
        Array.from(fila.cells, (celda) => celda.textContent?.trim()),
      );
      expect(filas).toEqual(
        ranking.map((producto, puesto) => [
          String(puesto + 1),
          producto.nombre,
          '3,0',
          String(producto.numeroValoraciones),
        ]),
      );
    }
    expect(pantalla.querySelectorAll('.barras li')).toHaveLength(10);
    const botones = pantalla.querySelectorAll<HTMLButtonElement>('.selector button');
    botones[1].click();
    fixture.detectChanges();
    expect(botones[0].getAttribute('aria-pressed')).toBe('false');
    expect(
      Array.from(pantalla.querySelectorAll('.nombre-barra'), (nombre) =>
        nombre.textContent?.trim(),
      ),
    ).toEqual(inverso.map((producto) => producto.nombre));
    http.expectNone(URL);
  });

  it.each([
    [0, 'No se puede conectar con el servidor.'],
    [401, 'Inicia sesión para consultar tus estadísticas.'],
    [403, 'No tienes permiso para consultar estas estadísticas.'],
  ])('distingue el error %i de un catálogo vacío', (codigo, mensaje) => {
    const fixture = TestBed.createComponent(EstadisticasValoraciones);
    const pantalla = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const peticion = TestBed.inject(HttpTestingController).expectOne(URL);
    if (codigo === 0) {
      peticion.error(new ProgressEvent('error'));
    } else {
      peticion.flush(null, { status: codigo, statusText: 'Error de autorización' });
    }
    fixture.detectChanges();
    expect(pantalla.querySelector('[role="alert"]')?.textContent?.trim()).toBe(mensaje);
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"], table, .grafico')).toBeNull();
  });
});
