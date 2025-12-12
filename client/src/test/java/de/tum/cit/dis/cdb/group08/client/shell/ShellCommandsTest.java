package de.tum.cit.dis.cdb.group08.client.shell;

import de.tum.cit.dis.cdb.group08.client.service.KVClientService;
import de.tum.cit.dis.cdb.group08.common.exception.DeleteException;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ShellCommandsTest {
    private static ShellCommands shellCommands;
    private static KVClientService kvClientService;

    @BeforeAll
    static void initialize() {
        kvClientService = mock(KVClientService.class);
        shellCommands = new ShellCommands(kvClientService);
    }

    @Test
    void putSuccessTest() {
        String testKey = "testKey";
        String testValue = "testValue";
        when(kvClientService.isConnected()).thenReturn(true);
        when(kvClientService.put(anyString(),anyString())).thenReturn(PutTupleResult.CREATED);
        String response = shellCommands.put(testKey, testValue);
        assertEquals(
                "The key-value pair has been successfully added to the database.\nServer Response: put_success " + testKey + " " +testValue,
                response);
    }

    @Test
    void putUpdateTest() {
        String testKey = "testKey";
        String testValue = "testValue";
        when(kvClientService.isConnected()).thenReturn(true);
        when(kvClientService.put(anyString(),anyString())).thenReturn(PutTupleResult.UPDATED);
        String response = shellCommands.put(testKey, testValue);
        assertEquals("The key-value pair has been updated successfully.\nServer Response: put_update " + testKey + " " + testValue,
                response);
    }

    @Test
    void getSuccessTest() {
        String testKey = "testKey";
        String testValue = "testValue";
        when(kvClientService.isConnected()).thenReturn(true);
        when(kvClientService.get(anyString())).thenReturn(testValue);
        String response = shellCommands.get(testKey);
        assertEquals("The get command executed successfully. key: " + testKey + " value: " + testValue +
                "\nServer Response: get_success " + testKey + " " + testValue, response);
    }

    @Test
    void getSuccessTestWithSpace() {
        String testKey = "testKey";
        String testValue = "testValue1 testValue2";
        when(kvClientService.isConnected()).thenReturn(true);
        when(kvClientService.get(anyString())).thenReturn(testValue);
        String response = shellCommands.get(testKey);
        assertEquals("The get command executed successfully. key: " + testKey + " value: " + testValue +
                "\nServer Response: get_success " + testKey + " " + testValue, response);
    }

    @Test
    void deleteSuccessTest() {
        String testKey = "testKey";
        when(kvClientService.isConnected()).thenReturn(true);
        String response = shellCommands.delete(testKey);
        assertEquals(
                "The corresponding key-value pair has been successfully deleted from the database.\nServer Response: delete_success " + testKey,
                response);
    }

    @Test
    void deleteFailTest() {
        String testKey = "testKey";
        when(kvClientService.isConnected()).thenReturn(true);
        doThrow(DeleteException.class).when(kvClientService).delete(testKey);
        String response = shellCommands.delete(testKey);
        System.out.println(response);
        assertEquals(
                "Error while attempting to delete the key-value pair from the database! Please check that you've entered the key correctly.\nServer response: null",
                response);
    }

}