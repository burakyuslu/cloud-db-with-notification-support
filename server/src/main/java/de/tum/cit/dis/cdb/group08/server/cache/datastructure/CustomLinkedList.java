package de.tum.cit.dis.cdb.group08.server.cache.datastructure;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

public class CustomLinkedList {
    private ListNode head;
    private ListNode tail;

    public CustomLinkedList() {
        this.head = null;
        this.tail = null;
    }

    public ListNode add(String key) {
        ListNode node = new ListNode(key);
        if (head == null) {
            head = node;
            tail = node;
        } else {
            tail.setNext(node);
            node.setPrev(tail);
            tail = node;
        }
        return node;
    }

    public void remove(ListNode node) {
        if (node == head) {
            head = node.getNext();
        }
        if (node == tail) {
            tail = node.getPrev();
        }
        if (node.getPrev() != null) {
            node.getPrev().setNext(node.getNext());
        }
        if (node.getNext() != null) {
            node.getNext().setPrev(node.getPrev());
        }
    }

    public String remove() {
        if (head == null) {
            return null;
        }

        String key = head.getKey();
        head = head.getNext();
        return key;
    }

    @Getter
    @Setter
    @RequiredArgsConstructor
    public static class ListNode {
        private final String key;
        private volatile ListNode prev;
        private volatile ListNode next;
    }
}
