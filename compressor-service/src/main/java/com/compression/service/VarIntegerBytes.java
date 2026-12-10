package com.compression.service;

import com.compression.exception.MalformedVarIntegerException;
import com.compression.exception.VarIntegerOverflowException;


public class VarIntegerBytes {
	public static byte[] encode(int value)  {
		if(value < 0) throw new VarIntegerOverflowException("VarInt cannot encode a negative value: " + value);
		byte[] buffer = new byte[5];
		int indx = 0;
		while((value & 0xFFFFFF80) != 0) {
			buffer[indx++] = (byte) ((value & 0x7F) | 0x80);
			value >>>= 7;
		}
		buffer[indx++] = (byte) (value & 0x7F);
		byte[] result = new byte[indx];
		System.arraycopy(buffer, 0, result, 0, indx);
		return result;
	}
	public static int decode(byte[] bytes) {
		if(bytes == null || bytes.length == 0) {
			throw new MalformedVarIntegerException("VarInt must contain at least one byte");
		}
		int value = 0;
		int shift = 0;
		for(int i=0;i<bytes.length;i++) {
			if(i >= 5) {
				throw new VarIntegerOverflowException("VarInt exceeds the supported 32-bit integer range");
			}
			byte b = bytes[i];
			int payload = b & 0x7F;
			if(shift == 28 && payload > 0x07) {
				throw new VarIntegerOverflowException("VarInt exceeds the supported 32-bit integer range");
			}
			value |= payload << shift;
			if((b & 0x80) == 0) return value;
			shift += 7;
		}
		throw new MalformedVarIntegerException("VarInt is missing its terminating byte");
	}
}
