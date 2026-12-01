import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { API_URL } from '../../api.config';
import { AuthService, Rol } from '../../core/auth.service';
import { Categoria } from '../../registro/registro-api';
import { DatosPerfil } from '../perfil.service';
import { VerPerfil } from './ver-perfil';

const A = '64b7f0c2a1b2c3d4e5f60718';
const B = '64b7f0c2a1b2c3d4e5f60719';
const RUTA_FAVORITAS = `${API_URL}/cliente/categorias-favoritas`;
const RUTA_CATEGORIAS = `${API_URL}/registro/categorias`;
const CATEGORIAS: Categoria[] = [
  { id: A, nombre: 'Cocina' },
  { id: B, nombre: 'Tecnología' },
];
const PERFIL: DatosPerfil = {
  id: '64b7f0c2a1b2c3d4e5f60001',
  email: 'ana@ejemplo.es',
  rol: 'CLIENTE',
  nombre: 'Ana',
  apellidos: 'García',
  dni: '12345678Z',
  telefono: '612345678',
  fechaNacimiento: '2000-05-15',
  avatar: 'avatar-01',
  nombreComercial: null,
  sede: null,
};

describe('CP-FAV-05: selector en Mi perfil con PerfilService y RegistroApiService reales', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [VerPerfil],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { restaurarSesion: vi.fn() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    // HU-14: la tarjeta de seguridad de la cuenta consulta /api/factores al abrirse; estas pruebas no tratan de ella
    http.match((peticion) => peticion.url.endsWith('/api/factores')).forEach((peticion) => peticion.flush({
      dosFactoresActivo: false, tercerFactorActivo: false, dosFactoresObligatorio: false, tercerFactorObligatorio: false,
      puedeDesactivar: true,
    }));
    http.verify();
  });

  function abrir(rol: Rol = 'CLIENTE') {
    const fixture = TestBed.createComponent(VerPerfil);
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: `${API_URL}/perfil` }).flush({ ...PERFIL, rol });
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: `${API_URL}/cliente/direcciones` }).flush([]);
    http.expectOne({ method: 'GET', url: `${API_URL}/metodos-pago` }).flush([]);
    fixture.detectChanges();
    return fixture;
  }

  function cargar(
    fixture: ComponentFixture<VerPerfil>,
    favoritas: string[] = [A],
    categorias: Categoria[] = CATEGORIAS,
  ) {
    http.expectOne({ method: 'GET', url: RUTA_CATEGORIAS }).flush(categorias);
    http
      .expectOne({ method: 'GET', url: RUTA_FAVORITAS })
      .flush({ categoriasFavoritas: favoritas });
    fixture.detectChanges();
  }

  function opciones(fixture: ComponentFixture<VerPerfil>): HTMLInputElement[] {
    return Array.from(fixture.nativeElement.querySelectorAll('input[type="checkbox"]'));
  }

  function opcion(fixture: ComponentFixture<VerPerfil>, nombre: string) {
    const input = opciones(fixture).find((elemento) =>
      elemento.closest('label')?.textContent?.includes(nombre),
    );
    expect(input, `Debe existir la categoría ${nombre}`).toBeDefined();
    return input!;
  }

  function marcar(fixture: ComponentFixture<VerPerfil>, nombre: string, checked: boolean) {
    const input = opcion(fixture, nombre);
    input.checked = checked;
    input.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  function boton(fixture: ComponentFixture<VerPerfil>): HTMLButtonElement {
    const elemento = fixture.nativeElement.querySelector('#guardar-categorias');
    expect(elemento).not.toBeNull();
    return elemento;
  }

  function guardar(fixture: ComponentFixture<VerPerfil>) {
    boton(fixture).click();
    fixture.detectChanges();
    return http.expectOne({ method: 'PUT', url: RUTA_FAVORITAS });
  }

  it.each(['CLIENTE', 'PREMIUM'] as const)(
    'carga, cambia, vuelve a consultar y vacía las favoritas de %s mediante HTTP',
    (rol) => {
      const primera = abrir(rol);
      expect(primera.nativeElement.textContent).toContain('Cargando tus categorías');
      cargar(primera);
      expect(opcion(primera, 'Cocina').checked).toBe(true);
      expect(opcion(primera, 'Tecnología').checked).toBe(false);
      marcar(primera, 'Cocina', false);
      marcar(primera, 'Tecnología', true);

      const cambio = guardar(primera);
      expect(cambio.request.body).toEqual({ categoriasFavoritas: [B] });
      expect(primera.nativeElement.textContent).toContain('Guardando categorías');
      expect(primera.nativeElement.textContent).not.toContain('Categorías favoritas guardadas.');
      cambio.flush({ categoriasFavoritas: [B] });
      primera.detectChanges();
      expect(primera.nativeElement.querySelector('[aria-live="polite"][aria-atomic="true"]').textContent).toContain(
        'Categorías favoritas guardadas.',
      );
      primera.destroy();

      const segunda = abrir(rol);
      cargar(segunda, [B]);
      expect(opcion(segunda, 'Cocina').checked).toBe(false);
      expect(opcion(segunda, 'Tecnología').checked).toBe(true);
      expect(boton(segunda).disabled).toBe(true);

      marcar(segunda, 'Tecnología', false);
      const vaciar = guardar(segunda);
      expect(vaciar.request.body).toEqual({ categoriasFavoritas: [] });
      vaciar.flush({ categoriasFavoritas: [] });
      segunda.detectChanges();
      expect(opciones(segunda).every((input) => !input.checked)).toBe(true);
      expect(boton(segunda).disabled).toBe(true);
    },
  );

  it('permite reintentar un PUT fallido y confirma la selección solo tras la respuesta correcta', () => {
    const fixture = abrir();
    cargar(fixture);
    marcar(fixture, 'Tecnología', true);

    guardar(fixture).flush(null, { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();
    expect(fixture.nativeElement.textContent).not.toContain('Categorías favoritas guardadas.');
    expect(opcion(fixture, 'Tecnología').checked).toBe(true);
    expect(boton(fixture).disabled).toBe(false);

    const reintento = guardar(fixture);
    expect(reintento.request.body).toEqual({ categoriasFavoritas: [A, B] });
    reintento.flush({ categoriasFavoritas: [A, B] });
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Categorías favoritas guardadas.');
    expect(boton(fixture).disabled).toBe(true);
  });

  it('recarga catálogo y favoritas tras el rechazo de una categoría eliminada', () => {
    const fixture = abrir();
    cargar(fixture);
    marcar(fixture, 'Tecnología', true);

    guardar(fixture).flush(
      { errores: { categoriasFavoritas: ['CATEGORIA_INEXISTENTE'] } },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      'ya no está disponible',
    );

    fixture.nativeElement.querySelector('#recargar-categorias').click();
    fixture.detectChanges();
    cargar(fixture, [A], [CATEGORIAS[0]]);

    expect(opciones(fixture)).toHaveLength(1);
    expect(opcion(fixture, 'Cocina').checked).toBe(true);
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    expect(boton(fixture).disabled).toBe(true);
    http.expectNone({ method: 'PUT', url: RUTA_FAVORITAS });
  });

  it('cancela la carga al salir del perfil y realiza consultas nuevas al volver', () => {
    const primera = abrir();
    const catalogoPendiente = http.expectOne({ method: 'GET', url: RUTA_CATEGORIAS });
    const favoritasPendientes = http.expectOne({ method: 'GET', url: RUTA_FAVORITAS });

    primera.destroy();

    expect(catalogoPendiente.cancelled).toBe(true);
    expect(favoritasPendientes.cancelled).toBe(true);
    const segunda = abrir();
    cargar(segunda, [B]);
    expect(opcion(segunda, 'Cocina').checked).toBe(false);
    expect(opcion(segunda, 'Tecnología').checked).toBe(true);
  });
});
