package com.mitocode.exception;

//Falta configuracion del servidor (por ejemplo ANTHROPIC_API_KEY): 503
public class MedibotUnavailableException extends RuntimeException {

    public MedibotUnavailableException(String message){
        super(message);
    }

}
