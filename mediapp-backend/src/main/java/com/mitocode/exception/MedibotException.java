package com.mitocode.exception;

//La API de Claude fallo o no respondio a tiempo: 502
public class MedibotException extends RuntimeException {

    public MedibotException(String message){
        super(message);
    }

}
