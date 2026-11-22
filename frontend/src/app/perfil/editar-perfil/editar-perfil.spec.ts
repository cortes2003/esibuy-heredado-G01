import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';

import { AuthService, Rol } from '../../core/auth.service';
import { RegistroApiService } from '../../registro/registro-api.service';
import { DatosPerfil, PerfilService } from '../perfil.service';
import { EditarPerfil } from './editar-perfil';

const A = '64b7f0c2a1b2c3d4e5f60718';
const B = '64b7f0c2a1b2c3d4e5f60719';
const C = '64b7f0c2a1b2c3d4e5f60720';
const CATEGORIAS = [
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

function servicios() {
  return {
    obtener: vi.fn(() => of(PERFIL)),
    avatares: vi.fn(() => of(['avatar-01', 'avatar-02'])),
    modificar: vi.fn(() => of(PERFIL)),
    obtenerCategoriasFavoritas: vi.fn(() => of({ categoriasFavoritas: [A] })),
    guardarCategoriasFavoritas: vi.fn((ids: readonly string[]) =>
      of({ categoriasFavoritas: [...ids] }),
    ),
  };
}

describe('CP-FAV-04: selector de categorías favoritas en EditarPerfil', () => {
  let perfil: ReturnType<typeof servicios>;
  let categorias: { categorias: ReturnType<typeof vi.fn> };
  let auth: { restaurarSesion: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    perfil = servicios();
    categorias = { categorias: vi.fn(() => of(CATEGORIAS)) };
    auth = { restaurarSesion: vi.fn().mockResolvedValue(undefined) };
    TestBed.configureTestingModule({
      imports: [EditarPerfil],
      providers: [
        provideRouter([]),
        { provide: PerfilService, useValue: perfil },
        { provide: RegistroApiService, useValue: categorias },
        { provide: AuthService, useValue: auth },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  function crear(rol: Rol = 'CLIENTE') {
    perfil.obtener.mockReturnValue(
      of({ ...PERFIL, rol, nombreComercial: rol === 'VENDEDOR' ? 'Tienda' : null }),
    );
    const fixture = TestBed.createComponent(EditarPerfil);
    fixture.detectChanges();
    return fixture;
  }

  function opciones(fixture: ComponentFixture<EditarPerfil>): HTMLInputElement[] {
    return Array.from(fixture.nativeElement.querySelectorAll('input[type="checkbox"]'));
  }

  function opcion(fixture: ComponentFixture<EditarPerfil>, nombre: string) {
    const input = opciones(fixture).find((elemento) =>
      elemento.closest('label')?.textContent?.includes(nombre),
    );
    expect(input, `Debe existir la categoría ${nombre}`).toBeDefined();
    return input!;
  }

  function marcar(fixture: ComponentFixture<EditarPerfil>, nombre: string, checked: boolean) {
    const input = opcion(fixture, nombre);
    input.checked = checked;
    input.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  function boton(fixture: ComponentFixture<EditarPerfil>): HTMLButtonElement {
    const elemento = fixture.nativeElement.querySelector('#guardar-categorias');
    expect(elemento, 'Debe existir el guardado independiente de categorías').not.toBeNull();
    return elemento;
  }

  function guardar(fixture: ComponentFixture<EditarPerfil>) {
    boton(fixture).click();
    fixture.detectChanges();
  }

  it.each(['CLIENTE', 'PREMIUM'] as const)('carga las categorías y favoritas de %s', (rol) => {
    const fixture = crear(rol);

    expect(categorias.categorias).toHaveBeenCalledOnce();
    expect(perfil.obtenerCategoriasFavoritas).toHaveBeenCalledOnce();
    expect(opcion(fixture, 'Cocina').checked).toBe(true);
    expect(opcion(fixture, 'Tecnología').checked).toBe(false);
    expect(boton(fixture).disabled).toBe(true);
    expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
  });

  it.each(['VENDEDOR', 'ADMIN'] as const)(
    'oculta el selector y evita sus peticiones para %s',
    (rol) => {
      const fixture = crear(rol);

      expect(fixture.nativeElement.querySelector('#titulo-categorias')).toBeNull();
      expect(opciones(fixture)).toHaveLength(0);
      expect(categorias.categorias).not.toHaveBeenCalled();
      expect(perfil.obtenerCategoriasFavoritas).not.toHaveBeenCalled();
    },
  );

  it('espera a completar la carga antes de permitir editar', () => {
    const pendiente = new Subject<{ categoriasFavoritas: string[] }>();
    perfil.obtenerCategoriasFavoritas.mockReturnValue(pendiente);
    const fixture = crear();

    expect(fixture.nativeElement.textContent).toContain('Cargando tus categorías');
    expect(opciones(fixture)).toHaveLength(0);
    expect(fixture.nativeElement.querySelector('#guardar-categorias')).toBeNull();

    pendiente.next({ categoriasFavoritas: [B] });
    pendiente.complete();
    fixture.detectChanges();

    expect(opcion(fixture, 'Tecnología').checked).toBe(true);
  });

  it('muestra las categorías recibidas del servidor en lugar de una lista fija', () => {
    categorias.categorias.mockReturnValue(of([{ id: C, nombre: 'Nuevas lecturas' }]));
    perfil.obtenerCategoriasFavoritas.mockReturnValue(of({ categoriasFavoritas: [C] }));
    const fixture = crear();

    expect(opciones(fixture)).toHaveLength(1);
    expect(opcion(fixture, 'Nuevas lecturas').checked).toBe(true);
  });

  it('permite seleccionar y deseleccionar, y detecta los cambios sin guardar', () => {
    const fixture = crear();

    marcar(fixture, 'Tecnología', true);
    expect(boton(fixture).disabled).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Cambios sin guardar');

    marcar(fixture, 'Tecnología', false);
    expect(boton(fixture).disabled).toBe(true);
    expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
  });

  it('guarda únicamente los IDs aunque existan cambios pendientes en el perfil', () => {
    const fixture = crear();
    const nombre: HTMLInputElement = fixture.nativeElement.querySelector('#nombre');
    nombre.value = 'Nombre pendiente';
    nombre.dispatchEvent(new Event('input', { bubbles: true }));
    marcar(fixture, 'Tecnología', true);

    guardar(fixture);

    expect(perfil.guardarCategoriasFavoritas).toHaveBeenCalledExactlyOnceWith([A, B]);
    expect(perfil.modificar).not.toHaveBeenCalled();
    expect(auth.restaurarSesion).not.toHaveBeenCalled();
    expect(TestBed.inject(Router).navigateByUrl).not.toHaveBeenCalled();
    expect(nombre.value).toBe('Nombre pendiente');
    expect(fixture.nativeElement.textContent).toContain('Categorías favoritas guardadas.');
    expect(boton(fixture).disabled).toBe(true);
  });

  it('permite quitar todas las favoritas enviando una lista vacía', () => {
    const fixture = crear();
    marcar(fixture, 'Cocina', false);

    guardar(fixture);

    expect(perfil.guardarCategoriasFavoritas).toHaveBeenCalledExactlyOnceWith([]);
    expect(opciones(fixture).every((input) => !input.checked)).toBe(true);
  });

  it('bloquea la edición y los envíos duplicados mientras guarda', () => {
    const pendiente = new Subject<{ categoriasFavoritas: string[] }>();
    perfil.guardarCategoriasFavoritas.mockReturnValue(pendiente);
    const fixture = crear();
    marcar(fixture, 'Tecnología', true);

    guardar(fixture);
    expect(boton(fixture).disabled).toBe(true);
    expect(boton(fixture).textContent).toContain('Guardando categorías');
    expect(opcion(fixture, 'Cocina').closest('fieldset')?.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('form button[type="submit"]').disabled).toBe(true);
    fixture.nativeElement
      .querySelector('form')
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    expect(perfil.modificar).not.toHaveBeenCalled();
    boton(fixture).click();
    expect(perfil.guardarCategoriasFavoritas).toHaveBeenCalledOnce();

    pendiente.next({ categoriasFavoritas: [A, B] });
    pendiente.complete();
    fixture.detectChanges();
    expect(opcion(fixture, 'Cocina').closest('fieldset')?.disabled).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Categorías favoritas guardadas.');
  });

  it('refleja la selección confirmada por el servidor', () => {
    perfil.guardarCategoriasFavoritas.mockReturnValue(of({ categoriasFavoritas: [B] }));
    const fixture = crear();
    marcar(fixture, 'Tecnología', true);

    guardar(fixture);

    expect(opcion(fixture, 'Cocina').checked).toBe(false);
    expect(opcion(fixture, 'Tecnología').checked).toBe(true);
    expect(boton(fixture).disabled).toBe(true);
  });

  it('conserva los cambios pendientes y no los anuncia como guardados si falla el PUT', () => {
    perfil.guardarCategoriasFavoritas.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );
    const fixture = crear();
    marcar(fixture, 'Tecnología', true);

    guardar(fixture);

    expect(opcion(fixture, 'Tecnología').checked).toBe(true);
    expect(boton(fixture).disabled).toBe(false);
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      'guardar las categorías',
    );
    expect(fixture.nativeElement.textContent).not.toContain('Categorías favoritas guardadas.');
    marcar(fixture, 'Tecnología', false);
    expect(boton(fixture).disabled).toBe(true);
  });

  it('avisa si una categoría desaparece antes de guardar y permite recargar la lista', () => {
    perfil.guardarCategoriasFavoritas.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: { errores: { categoriasFavoritas: ['CATEGORIA_INEXISTENTE'] } },
          }),
      ),
    );
    const fixture = crear();
    marcar(fixture, 'Tecnología', true);
    guardar(fixture);

    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      'ya no está disponible',
    );
    categorias.categorias.mockReturnValue(of([{ id: A, nombre: 'Cocina' }]));
    fixture.nativeElement.querySelector('#recargar-categorias').click();
    fixture.detectChanges();

    expect(opciones(fixture)).toHaveLength(1);
    expect(opcion(fixture, 'Cocina').checked).toBe(true);
    expect(categorias.categorias).toHaveBeenCalledTimes(2);
  });

  it.each(['categorias', 'favoritas'] as const)(
    'muestra el error al cargar %s y permite reintentar',
    (origen) => {
      const fallo = throwError(() => new HttpErrorResponse({ status: 0 }));
      if (origen === 'categorias') categorias.categorias.mockReturnValueOnce(fallo);
      else perfil.obtenerCategoriasFavoritas.mockReturnValueOnce(fallo);
      const fixture = crear();

      expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
        'cargar las categorías',
      );
      expect(opciones(fixture)).toHaveLength(0);
      expect(fixture.nativeElement.querySelector('#guardar-categorias')).toBeNull();

      fixture.nativeElement.querySelector('#recargar-categorias').click();
      fixture.detectChanges();

      expect(opcion(fixture, 'Cocina').checked).toBe(true);
      expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
    },
  );

  it('recupera la selección guardada al volver a abrir el perfil', () => {
    let guardadas = [A];
    perfil.obtenerCategoriasFavoritas.mockImplementation(() =>
      of({ categoriasFavoritas: guardadas }),
    );
    perfil.guardarCategoriasFavoritas.mockImplementation((ids) => {
      guardadas = [...ids];
      return of({ categoriasFavoritas: guardadas });
    });
    const primera = crear();
    marcar(primera, 'Tecnología', true);
    guardar(primera);
    primera.destroy();

    const segunda = crear();

    expect(opcion(segunda, 'Cocina').checked).toBe(true);
    expect(opcion(segunda, 'Tecnología').checked).toBe(true);
    expect(perfil.obtenerCategoriasFavoritas).toHaveBeenCalledTimes(2);
  });

  it('muestra el estado vacío cuando no hay categorías disponibles', () => {
    categorias.categorias.mockReturnValue(of([]));
    perfil.obtenerCategoriasFavoritas.mockReturnValue(of({ categoriasFavoritas: [] }));
    const fixture = crear();

    expect(fixture.nativeElement.textContent).toContain('No hay categorías disponibles.');
    expect(opciones(fixture)).toHaveLength(0);
    expect(boton(fixture).disabled).toBe(true);
  });

  it('ofrece únicamente categorías existentes aunque lleguen referencias antiguas', () => {
    perfil.obtenerCategoriasFavoritas.mockReturnValue(of({ categoriasFavoritas: [A, C] }));
    const fixture = crear();
    marcar(fixture, 'Tecnología', true);

    guardar(fixture);

    expect(perfil.guardarCategoriasFavoritas).toHaveBeenCalledExactlyOnceWith([A, B]);
  });

  it('mantiene el guardado anterior de datos personales independiente de las favoritas', async () => {
    const fixture = crear();
    const nombre: HTMLInputElement = fixture.nativeElement.querySelector('#nombre');
    nombre.value = 'Otro nombre';
    nombre.dispatchEvent(new Event('input', { bubbles: true }));

    fixture.nativeElement
      .querySelector('form')
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(perfil.modificar).toHaveBeenCalledWith(
      expect.objectContaining({ nombre: 'Otro nombre' }),
    );
    expect(perfil.guardarCategoriasFavoritas).not.toHaveBeenCalled();
    expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledWith('/perfil');
  });
});
