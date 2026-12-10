package com.compression.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.compression.exception.InvalidCompressedFileException;
import com.compression.exception.MalformedVarIntegerException;
import com.compression.exception.MissingCompressionMetadataException;
import com.compression.model.ByteArrayWrapper;
import com.compression.model.CompressionMetadata;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Service
@RequiredArgsConstructor 
public class DriverService {
	private final FileHandlingService fileHandler;
	private final DictionaryService dictionaryHandler;
	private final CompressionService compressionHandler;
	@Getter @Setter private ArrayList<CompressionMetadata> compressionHistory = new ArrayList<>();
	private boolean storePrimitives = true;
	
	public void setVerbosity(boolean file, boolean dictionary, boolean compression) {
		this.fileHandler.setVerbose(file);
		this.dictionaryHandler.setVerbose(dictionary);
		this.compressionHandler.setVerbose(compression);
	}
	public byte[] compressFileSinglePhase(File file) throws IOException {
		String fileName = file.getName();
		String fileDirectory = file.getAbsolutePath();
		byte[] byteCode = this.fileHandler.readFileByte(file);
//		byteCode = this.compressionHandler.startCompression(byteCode, this.dictionaryHandler.createDictionaryLinear(byteCode));
		byteCode = this.compressionHandler.startCompression(byteCode, this.dictionaryHandler.createDictionaryDAC(byteCode));
		this.compressionHistory.clear();
		this.compressionHistory.add(new CompressionMetadata(this.compressionHandler.getSortedBytes(), this.compressionHandler.getIndiceList()));
		System.out.println("SINGLE PHASE COMPRESSION FINISHED");
		File directory = new File(fileDirectory+"_dir");
		if(!directory.exists() && !directory.mkdir()) {
			throw new IOException("Unable to create compression directory: " + directory);
		}
		File compressedFile = new File(fileDirectory+"_dir\\"+fileName+".compressed");
		File metadataFile = new File(fileDirectory+"_dir\\"+fileName+".compressed.metadata");
		if(compressedFile.exists() || metadataFile.exists()) {
			if(compressedFile.exists() && !compressedFile.delete()) {
				throw new IOException("Unable to replace compressed file: " + compressedFile);
			}
			if(metadataFile.exists() && !metadataFile.delete()) {
				throw new IOException("Unable to replace metadata file: " + metadataFile);
			}
		}
		this.fileHandler.writeFileByte(byteCode, compressedFile);
		if(storePrimitives) {
			this.fileHandler.writeFileByte(serializeDictionary(this.compressionHistory.get(0).getSortedBytes()), new File(fileDirectory+"_dir\\"+fileName+".compressed.dictionary.metadata"));
			this.fileHandler.writeFileByte(serializeIndices(this.compressionHistory.get(0).getCompressedIndices()), new File(fileDirectory+"_dir\\"+fileName+".compressed.indices.metadata"));
		} else {
			this.fileHandler.writeObjectByte(this.compressionHistory, metadataFile);
		}
		return byteCode;
	}
	private byte[] serializeDictionary(ArrayList<ByteArrayWrapper> list) throws IOException {
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		for(ByteArrayWrapper wrapper : list) {
			byte[] data = wrapper.getData();
			baos.write(VarIntegerBytes.encode(data.length));
			baos.write(data);
		}
		return baos.toByteArray();
	}
	private byte[] serializeIndices(ArrayList<Integer> list) throws IOException {
		ByteArrayOutputStream outputStream = new ByteArrayOutputStream(list.size()*5);
		int delta = 0;
		for(Integer n : list) {
			byte[] bytes = VarIntegerBytes.encode(n-delta);
			outputStream.write(bytes);
			delta = n;
		}
		return outputStream.toByteArray();
	}
	public byte[] decompressFileSinglePhase(File file) throws IOException, ClassNotFoundException {
		String fileName = file.getName();
		if(!fileName.endsWith(".compressed")) {
			throw new InvalidCompressedFileException("File name must end with .compressed: " + fileName);
		}
		String fileDirectory = file.getAbsolutePath();
		byte[] byteCode = this.fileHandler.readFileByte(file);
		this.compressionHistory.clear();
		if(storePrimitives) {
			File dictionaryFile = new File(fileDirectory+".dictionary.metadata");
			File indicesFile = new File(fileDirectory+".indices.metadata");
			if(!dictionaryFile.isFile() || !indicesFile.isFile()) {
				throw new MissingCompressionMetadataException("Compressed dictionary or indices metadata is missing for: " + file);
			}
			ArrayList<ByteArrayWrapper> byteList = deserializeDictionary(this.fileHandler.readFileByte(dictionaryFile));
			ArrayList<Integer> indiceList = deserializeIndices(this.fileHandler.readFileByte(indicesFile));
			this.compressionHistory.add(new CompressionMetadata(byteList, indiceList));
		} else {
			File metadataFile = new File(fileDirectory+".metadata");
			if(!metadataFile.isFile()) {
				throw new MissingCompressionMetadataException("Compression metadata is missing for: " + file);
			}
			this.compressionHistory = this.fileHandler.readObjectByte(metadataFile, ArrayList.class);
		}
		if(this.compressionHistory == null || this.compressionHistory.isEmpty()) {
			throw new MissingCompressionMetadataException("Compression metadata is empty for: " + file);
		} else {
			this.compressionHandler.setSortedBytes(this.compressionHistory.get(0).getSortedBytes());
			this.compressionHandler.setIndiceList(this.compressionHistory.get(0).getCompressedIndices());
			byteCode = this.compressionHandler.startDecompression(byteCode);
			this.fileHandler.writeFileByte(byteCode, new File(fileDirectory.substring(0,fileDirectory.length()-11)));
		}
		return byteCode;
	}
	private ArrayList<ByteArrayWrapper> deserializeDictionary(byte[] bytes) {
		ArrayList<ByteArrayWrapper> list = new ArrayList<ByteArrayWrapper>();
		int i = 0;
		int size = bytes.length;
		for(int j=i;j<size;j++) {
			if((bytes[j] & 0x80) == 0) {
				byte[] buffer = new byte[(j-i)+1];
				System.arraycopy(bytes, i, buffer, 0, (j-i)+1);
				int length = VarIntegerBytes.decode(buffer);
				if(length < 0 || j+1+length > size) {
					throw new MalformedVarIntegerException("Dictionary metadata length is outside the available data");
				}
				buffer = new byte[length];
				System.arraycopy(bytes, j+1, buffer, 0, length);
				list.add(new ByteArrayWrapper(buffer));
				i = j+length+1;
				j += length;
			}
		}
		return list;
	}
	private ArrayList<Integer> deserializeIndices(byte[] bytes) {
		ArrayList<Integer> list = new ArrayList<Integer>();
		int i = 0;
		int size = bytes.length;
		int delta = 0;
		for(int j=i;j<size;j++) {
			if((bytes[j] & 0x80) == 0) {
				byte[] buffer = new byte[(j-i)+1];
				System.arraycopy(bytes, i, buffer, 0, (j-i)+1);
				int decodedDelta = VarIntegerBytes.decode(buffer);
				try {
					delta = Math.addExact(delta, decodedDelta);
				} catch (ArithmeticException exception) {
					throw new com.compression.exception.VarIntegerOverflowException("Compressed indices exceed the supported integer range", exception);
				}
				list.add(delta);
				i = j+1;
			}
		}
		return list;
	}
	public byte[] compressFile(File file, double threshold) throws IOException {
		if(threshold<5) threshold = 5;
		this.compressionHistory.clear();
		String fileName = file.getName();
		String fileDirectory = file.getAbsolutePath();
		byte[] currentBytes = fileHandler.readFileByte(file);
		double compressionRate = 100;
		int originalBytes = currentBytes.length;
		int byteSize = originalBytes;
		int itr=1;
		while(!(compressionRate<threshold)) {
			System.out.println("compression itr = "+itr);
			currentBytes = this.compressionHandler.startCompression(currentBytes, this.dictionaryHandler.createDictionaryLinear(currentBytes));
			compressionRate = 100-(((double)currentBytes.length)/byteSize)*100;
			System.out.println("ITR ["+itr+"] : reductedBytes = ["+(byteSize - currentBytes.length)+"] ; byteSize = [old = ["+byteSize+"] ; new = ["+(currentBytes.length)+"]] ; compressionRate = ["+compressionRate+"]");
			byteSize = currentBytes.length;
			this.compressionHistory.add(new CompressionMetadata(new ArrayList<>(this.compressionHandler.getSortedBytes()), new ArrayList<>(this.compressionHandler.getIndiceList())));
			itr++;
			if(itr>10) break;
		}
		System.out.println("COMPRESSION STOPPED AFTER "+itr+" ITERATIONS WITH THE COMPRESSION RATE ON THE LAST ITERATION ["+compressionRate+"%] AND TOTAL COMPRESSION OF ["+(100-((((double)byteSize)/originalBytes)*100))+"%]");
		System.out.println(this.compressionHistory.stream().map(new Function<CompressionMetadata, String>() {

			@Override
			public String apply(CompressionMetadata t) {
				return "+ ["+t.getSortedBytes().size()+"] ELEMENTS";
			}
			
		}).toList());
		File directory = new File(fileDirectory+"_dir");
		if(!directory.exists() && !directory.mkdir()) {
			throw new IOException("Unable to create compression directory: " + directory);
		}
		File compressedFile = new File(fileDirectory+"_dir\\"+fileName+".compressed");
		File metadataFile = new File(fileDirectory+"_dir\\"+fileName+".compressed.metadata");
		if(compressedFile.exists() || metadataFile.exists()) {
			if(compressedFile.exists() && !compressedFile.delete()) {
				throw new IOException("Unable to replace compressed file: " + compressedFile);
			}
			if(metadataFile.exists() && !metadataFile.delete()) {
				throw new IOException("Unable to replace metadata file: " + metadataFile);
			}
		}
		this.fileHandler.writeFileByte(currentBytes, compressedFile);
		this.fileHandler.writeObjectByte(this.compressionHistory, metadataFile);
		return currentBytes;
	}
	public byte[] decompressFile(File file) throws IOException, ClassNotFoundException {
		String fileName = file.getName();
		if(!fileName.endsWith(".compressed")) {
			throw new InvalidCompressedFileException("File name must end with .compressed: " + fileName);
		}
		String fileDirectory = file.getAbsolutePath();
		byte[] byteCode = this.fileHandler.readFileByte(file);
		File metadataFile = new File(fileDirectory+".metadata");
		if(!metadataFile.isFile()) {
			throw new MissingCompressionMetadataException("Compression metadata is missing for: " + file);
		}
		this.compressionHistory = this.fileHandler.readObjectByte(metadataFile, ArrayList.class);
		if(this.compressionHistory == null || this.compressionHistory.isEmpty()) {
			throw new MissingCompressionMetadataException("Compression metadata is empty for: " + file);
		} else {
			for(int i=this.compressionHistory.size()-1;i>=0;i--) {
				System.out.println("decompression itr = "+(i+1));
				System.out.println("size sorted "+this.compressionHistory.get(i).getSortedBytes().size());
				this.compressionHandler.setSortedBytes(this.compressionHistory.get(i).getSortedBytes());
				this.compressionHandler.setIndiceList(this.compressionHistory.get(i).getCompressedIndices());
				byteCode = this.compressionHandler.startDecompression(byteCode);
			}
			this.fileHandler.writeFileByte(byteCode, new File((fileName.endsWith(".compressed")?fileDirectory.substring(0,fileDirectory.length()-11):fileDirectory.concat(".decompressed"))));
			System.out.println("DECOMPRESSED FILE BACK TO "+byteCode.length+" BYTES");
		}
		return byteCode;
	}
}
