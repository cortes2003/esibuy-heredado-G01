package com.esibuy.esibuy_backend.repositorio;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.esibuy.esibuy_backend.modelo.Pago;

public interface RepositorioPago extends MongoRepository<Pago, String> {
    @org.springframework.data.mongodb.repository.Query("{ 'idPedido': ?0, 'idCliente': ?1 }")
    java.util.Optional<Pago> buscarDelCliente(org.bson.types.ObjectId pedido, org.bson.types.ObjectId cliente);
}