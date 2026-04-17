package com.gainscha.sdk.demo.util;

import java.util.concurrent.ConcurrentLinkedQueue;

public class DataQueue<T> {
    private final ConcurrentLinkedQueue<T> queue = new ConcurrentLinkedQueue<>();

    public void enqueue(T element){
        queue.add(element);
    }

    public T dequeue(){
        return queue.poll();
    }

    public boolean isEmpty(){
        return queue.isEmpty();
    }
}

