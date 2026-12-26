package com.peachice.whitedragon;
public class PhoneToolsTest{
    public static void main(String[] args){
        if(!PhoneTools.validAlarm(0,0)||!PhoneTools.validAlarm(23,59)||PhoneTools.validAlarm(24,0)||PhoneTools.validAlarm(-1,0)||PhoneTools.validAlarm(0,60)||PhoneTools.validAlarm(0,-1))throw new AssertionError("alarm bound");
        if(!PhoneTools.validTimer(1)||!PhoneTools.validTimer(86400)||PhoneTools.validTimer(0)||PhoneTools.validTimer(-1)||PhoneTools.validTimer(86401))throw new AssertionError("timer bound");
        System.out.println("PhoneToolsTest: alarm 00:00-23:59, timer 1s-24h bounds passed.");
    }
}
