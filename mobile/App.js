import React, { useEffect, useState } from 'react';
import { Text, View, FlatList, Button } from 'react-native';
import axios from 'axios';

export default function App() {
  const [lists, setLists] = useState([]);

  useEffect(() => {
    axios.get('http://10.0.2.2:8080/api/lists').then(r => setLists(r.data)).catch(e => console.log(e));
  }, []);

  return (
    <View style={{flex:1, padding:20, paddingTop:50}}>
      <Text style={{fontSize:22, fontWeight:'bold'}}>HabitTracker (mobile)</Text>
      <FlatList data={lists} keyExtractor={item => item.id} renderItem={({item}) => (
        <View style={{padding:10, borderBottomWidth:1}}>
          <Text>{item.nom}</Text>
        </View>
      )} />
      <Button title="Refresh" onPress={()=>{ axios.get('http://10.0.2.2:8080/api/lists').then(r=>setLists(r.data)) }} />
    </View>
  );
}
