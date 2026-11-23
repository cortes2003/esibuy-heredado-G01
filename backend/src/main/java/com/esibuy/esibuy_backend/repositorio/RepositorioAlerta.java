package com.esibuy.esibuy_backend.repositorio;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.esibuy.esibuy_backend.modelo.Alerta;

public interface RepositorioAlerta extends MongoRepository<Alerta, String> {
    @Query(value = "{ 'idCliente': ?0 }", sort = "{ 'fecha': -1, '_id': -1 }")
    List<Alerta> buscarPorCliente(ObjectId idCliente);
}
