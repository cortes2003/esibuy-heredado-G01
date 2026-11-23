import { HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiInterceptor } from '../core/api.interceptor';
import { AuthService } from '../core/auth.service';
import { PerfilService } from './perfil.service';

const API = 'http://localhost:8080/api';
const RUTA = `${API}/cliente/categorias-favoritas`;
const CSRF = `${API}/auth/csrf`;
const CATEGORIA = '64b7f0c2a1b2c3d4e5f60718';
const esperar = () => new Promise<void>((resolver) => setTimeout(resolver, 0));

describe('CP-FAV-06: categorías favoritas con apiInterceptor y AuthService reales', () => {
  let perfil: PerfilService;
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([apiInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    perfil = TestBed.inject(PerfilService);
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  afterEach(() => http.verify());

  async function servirToken(token: string) {
    const peticion = http.expectOne({ method: 'GET', url: CSRF });
    expect(peticion.request.withCredentials).toBe(true);
    peticion.flush({ token, headerName: 'X-CSRF-TOKEN' });
    await esperar();
  }

  function envio(token: string, seleccion: string[] = [CATEGORIA]) {
    const peticion = http.expectOne({ method: 'PUT', url: RUTA });
    expect(peticion.request.withCredentials).toBe(true);
    expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe(token);
    expect(peticion.request.body).toEqual({ categoriasFavoritas: seleccion });
    return peticion;
  }

  it('consulta las favoritas con credenciales de sesión y sin solicitar un token CSRF', async () => {
    const resultado = firstValueFrom(perfil.obtenerCategoriasFavoritas());

    const peticion = http.expectOne({ method: 'GET', url: RUTA });
    expect(peticion.request.withCredentials).toBe(true);
    expect(peticion.request.headers.has('X-CSRF-TOKEN')).toBe(false);
    http.expectNone(CSRF);
    peticion.flush({ categoriasFavoritas: [CATEGORIA] });

    expect(await resultado).toEqual({ categoriasFavoritas: [CATEGORIA] });
  });

  it('pide el token, lo envía en la cabecera y lo reutiliza en la misma sesión', async () => {
    const primera = firstValueFrom(perfil.guardarCategoriasFavoritas([CATEGORIA]));
    await servirToken('token-vigente');
    envio('token-vigente').flush({ categoriasFavoritas: [CATEGORIA] });
    expect(await primera).toEqual({ categoriasFavoritas: [CATEGORIA] });

    const segunda = firstValueFrom(perfil.guardarCategoriasFavoritas([]));
    await esperar();
    http.expectNone(CSRF);
    envio('token-vigente', []).flush({ categoriasFavoritas: [] });

    expect(await segunda).toEqual({ categoriasFavoritas: [] });
  });

  it('ante un 403 renueva el token y reintenta la misma selección una sola vez', async () => {
    const resultado = firstValueFrom(perfil.guardarCategoriasFavoritas([CATEGORIA]));
    await servirToken('token-anterior');
    envio('token-anterior').flush(null, { status: 403, statusText: 'Forbidden' });

    await servirToken('token-renovado');
    envio('token-renovado').flush({ categoriasFavoritas: [CATEGORIA] });

    expect(await resultado).toEqual({ categoriasFavoritas: [CATEGORIA] });
    http.expectNone(CSRF);
  });

  it('propaga un segundo 403 y detiene los reintentos', async () => {
    const resultado = firstValueFrom(perfil.guardarCategoriasFavoritas([CATEGORIA])).catch(
      (error: HttpErrorResponse) => error,
    );
    await servirToken('token-anterior');
    envio('token-anterior').flush(null, { status: 403, statusText: 'Forbidden' });
    await servirToken('token-renovado');
    envio('token-renovado').flush(null, { status: 403, statusText: 'Forbidden' });

    const error = await resultado;
    expect(error).toBeInstanceOf(HttpErrorResponse);
    expect((error as HttpErrorResponse).status).toBe(403);
    http.expectNone(CSRF);
    http.expectNone(RUTA);
  });

  it('si falla la obtención del token no envía el PUT sin protección', async () => {
    const resultado = firstValueFrom(perfil.guardarCategoriasFavoritas([CATEGORIA])).catch(
      (error: HttpErrorResponse) => error,
    );
    http.expectOne({ method: 'GET', url: CSRF }).flush(null, {
      status: 503,
      statusText: 'Service Unavailable',
    });

    const error = await resultado;
    expect(error).toBeInstanceOf(HttpErrorResponse);
    expect((error as HttpErrorResponse).status).toBe(503);
    http.expectNone(RUTA);
  });

  it('devuelve un error de validación sin renovar el token ni repetir el PUT', async () => {
    const resultado = firstValueFrom(perfil.guardarCategoriasFavoritas([CATEGORIA])).catch(
      (error: HttpErrorResponse) => error,
    );
    await servirToken('token-vigente');
    envio('token-vigente').flush(
      { errores: { categoriasFavoritas: ['CATEGORIA_INEXISTENTE'] } },
      { status: 400, statusText: 'Bad Request' },
    );

    const error = await resultado;
    expect((error as HttpErrorResponse).status).toBe(400);
    expect((error as HttpErrorResponse).error.errores.categoriasFavoritas).toEqual([
      'CATEGORIA_INEXISTENTE',
    ]);
    http.expectNone(CSRF);
    http.expectNone(RUTA);
  });

  it('ante un 401 descarta la sesión local y vuelve al login', async () => {
    const restauracion = auth.restaurarSesion();
    http.expectOne(`${API}/auth/me`).flush({
      id: '64b7f0c2a1b2c3d4e5f60001',
      email: 'ana@ejemplo.es',
      nombre: 'Ana',
      rol: 'CLIENTE',
    });
    await restauracion;
    expect(auth.usuario()).not.toBeNull();
    const resultado = firstValueFrom(perfil.obtenerCategoriasFavoritas()).catch(
      (error: HttpErrorResponse) => error,
    );

    http.expectOne({ method: 'GET', url: RUTA }).flush(null, {
      status: 401,
      statusText: 'Unauthorized',
    });

    expect(((await resultado) as HttpErrorResponse).status).toBe(401);
    expect(auth.usuario()).toBeNull();
    expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledExactlyOnceWith('/login');
  });
});
