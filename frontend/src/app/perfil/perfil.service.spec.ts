import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_URL } from '../core/api';
import { PerfilService } from './perfil.service';

describe('CP-FAV-04: peticiones de categorías favoritas de PerfilService', () => {
  const API = 'https://api.ejemplo.test';
  const URL = `${API}/api/cliente/categorias-favoritas`;
  const ID = '64b7f0c2a1b2c3d4e5f60718';
  let servicio: PerfilService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_URL, useValue: API },
      ],
    });
    servicio = TestBed.inject(PerfilService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta la selección mediante GET usando la URL configurada', () => {
    let recibida: unknown;
    servicio.obtenerCategoriasFavoritas().subscribe((respuesta) => (recibida = respuesta));

    const peticion = http.expectOne(URL);
    expect(peticion.request.method).toBe('GET');
    peticion.flush({ categoriasFavoritas: [ID] });

    expect(recibida).toEqual({ categoriasFavoritas: [ID] });
  });

  it('envía únicamente categoriasFavoritas mediante PUT y conserva la lista original', () => {
    const seleccion = [ID];
    let recibida: unknown;
    servicio.guardarCategoriasFavoritas(seleccion).subscribe((respuesta) => (recibida = respuesta));

    const peticion = http.expectOne(URL);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({ categoriasFavoritas: [ID] });
    expect(peticion.request.body.categoriasFavoritas).not.toBe(seleccion);
    peticion.flush({ categoriasFavoritas: [ID] });

    expect(seleccion).toEqual([ID]);
    expect(recibida).toEqual({ categoriasFavoritas: [ID] });
  });

  it('permite vaciar la selección', () => {
    servicio.guardarCategoriasFavoritas([]).subscribe();

    const peticion = http.expectOne(URL);
    expect(peticion.request.body).toEqual({ categoriasFavoritas: [] });
    peticion.flush({ categoriasFavoritas: [] });
  });

  it('propaga el error del servidor para que el selector pueda mostrarlo', () => {
    let recibido: HttpErrorResponse | undefined;
    servicio.guardarCategoriasFavoritas([ID]).subscribe({ error: (error) => (recibido = error) });

    http
      .expectOne(URL)
      .flush(
        { errores: { categoriasFavoritas: ['CATEGORIA_INEXISTENTE'] } },
        { status: 400, statusText: 'Bad Request' },
      );

    expect(recibido?.status).toBe(400);
    expect(recibido?.error.errores.categoriasFavoritas).toEqual(['CATEGORIA_INEXISTENTE']);
  });
});
